package aiclient

import (
	"bytes"
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"mime/multipart"
	"net/http"
	"strings"
	"time"
)

type Prediction struct {
	Label      string  `json:"label"`      // khớp với foods.label
	Confidence float64 `json:"confidence"` // 0..1
}

// ErrBadImage: service AI không giải mã được ảnh (trả 400)
var ErrBadImage = errors.New("aiclient: cannot decode image")

// FrameResult: trạng thái chốt của 1 camera sau khi AI nhận thêm 1 khung (POST /frames/:device_id)
type FrameResult struct {
	Status        string       `json:"status"`         // none | confirming (đang gom khung) | confirmed
	Streak        int          `json:"streak"`         // số khung liền cùng 1 món vượt ngưỡng
	JustConfirmed bool         `json:"just_confirmed"` // true đúng 1 lần, lúc vừa chốt: Go lưu scan với Result
	Top           []Prediction `json:"top"`            // top-k của khung này
	Result        []Prediction `json:"result"`         // trung bình các khung đã chốt, chỉ có khi JustConfirmed
}

type Client struct {
	baseURL string
	http    *http.Client
	// Hết giờ thì trả lỗi, handler đổi thành 502 "AI service unavailable" (app đã có bản dịch).
	// FrameTimeout dùng cho cả khung camera và khung phiên quét điện thoại (app chờ từng khung).
	PredictTimeout time.Duration
	FrameTimeout   time.Duration
}

func New(baseURL string) *Client {
	return &Client{
		baseURL:        strings.TrimRight(baseURL, "/"),
		http:           &http.Client{},
		PredictTimeout: 15 * time.Second,
		FrameTimeout:   5 * time.Second,
	}
}

// Predict gửi ảnh sang service AI: POST {baseURL}/predict, form-data field "file".
// Service AI trả về: {"predictions": [{"label": "pho_bo", "confidence": 0.92}, ...]}
// Nhóm AI dùng format khác thì chỉ sửa hàm này.
func (c *Client) Predict(ctx context.Context, image []byte) ([]Prediction, error) {
	ctx, cancel := context.WithTimeout(ctx, c.PredictTimeout)
	defer cancel()
	var body bytes.Buffer
	w := multipart.NewWriter(&body)
	part, err := w.CreateFormFile("file", "image")
	if err != nil {
		return nil, err
	}
	if _, err := part.Write(image); err != nil {
		return nil, err
	}
	if err := w.Close(); err != nil {
		return nil, err
	}

	req, err := http.NewRequestWithContext(ctx, http.MethodPost, c.baseURL+"/predict", &body)
	if err != nil {
		return nil, err
	}
	req.Header.Set("Content-Type", w.FormDataContentType())

	resp, err := c.http.Do(req)
	if err != nil {
		return nil, err
	}
	defer resp.Body.Close()
	if resp.StatusCode != http.StatusOK {
		return nil, fmt.Errorf("aiclient: status %d", resp.StatusCode)
	}

	var out struct {
		Predictions []Prediction `json:"predictions"`
	}
	if err := json.NewDecoder(resp.Body).Decode(&out); err != nil {
		return nil, err
	}
	return out.Predictions, nil
}

// ResetFrames xoá trạng thái chốt của camera deviceID ở AI: POST {baseURL}/frames/{deviceID}/reset.
// Gọi lúc máy quét bấm "Quét": kiosk tắt camera giữa 2 lượt nên AI không thấy món bị nhấc ra,
// không xoá thì quét lại cùng món không bao giờ just_confirmed (C6-1).
func (c *Client) ResetFrames(ctx context.Context, deviceID uint) error {
	ctx, cancel := context.WithTimeout(ctx, c.FrameTimeout)
	defer cancel()
	req, err := http.NewRequestWithContext(ctx, http.MethodPost, fmt.Sprintf("%s/frames/%d/reset", c.baseURL, deviceID), nil)
	if err != nil {
		return err
	}
	resp, err := c.http.Do(req)
	if err != nil {
		return err
	}
	resp.Body.Close()
	if resp.StatusCode != http.StatusOK {
		return fmt.Errorf("aiclient: reset status %d", resp.StatusCode)
	}
	return nil
}

// Frame gửi 1 khung JPEG của camera deviceID sang AI: POST {baseURL}/frames/{deviceID}, body là ảnh thô.
// AI giữ logic chốt nhiều khung riêng cho từng camera (AI/ai-service/decision.py); Go không đoán lại.
func (c *Client) Frame(ctx context.Context, deviceID uint, jpeg []byte) (*FrameResult, error) {
	ctx, cancel := context.WithTimeout(ctx, c.FrameTimeout)
	defer cancel()
	req, err := http.NewRequestWithContext(ctx, http.MethodPost, fmt.Sprintf("%s/frames/%d", c.baseURL, deviceID), bytes.NewReader(jpeg))
	if err != nil {
		return nil, err
	}
	req.Header.Set("Content-Type", "image/jpeg")
	resp, err := c.http.Do(req)
	if err != nil {
		return nil, err
	}
	defer resp.Body.Close()
	if resp.StatusCode == http.StatusBadRequest {
		return nil, ErrBadImage
	}
	if resp.StatusCode != http.StatusOK {
		return nil, fmt.Errorf("aiclient: status %d", resp.StatusCode)
	}
	var out FrameResult
	if err := json.NewDecoder(resp.Body).Decode(&out); err != nil {
		return nil, err
	}
	return &out, nil
}

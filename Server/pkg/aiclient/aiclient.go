package aiclient

import (
	"bytes"
	"context"
	"encoding/json"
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

type Client struct {
	baseURL string
	http    *http.Client
}

func New(baseURL string) *Client {
	return &Client{
		baseURL: strings.TrimRight(baseURL, "/"),
		// model chạy ~40 ms/ảnh và đã nạp sẵn lúc server.py khởi động: quá 10 giây là AI treo, báo lỗi sớm
		http: &http.Client{Timeout: 10 * time.Second},
	}
}

// Predict gửi ảnh sang service AI: POST {baseURL}/predict, form-data field "file".
// Service AI trả về: {"predictions": [{"label": "pho_bo", "confidence": 0.92}, ...]}
// Nhóm AI dùng format khác thì chỉ sửa hàm này.
func (c *Client) Predict(ctx context.Context, image []byte) ([]Prediction, error) {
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

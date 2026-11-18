package translation

import (
	"bytes"
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"html"
	"io"
	"log"
	"net/http"
	"net/url"
	"strings"
	"time"
	"unicode"
	"unicode/utf8"

	"golang.org/x/text/language"
)

const (
	myMemoryURL   = "https://api.mymemory.translated.net/get"
	azureEndpoint = "https://api.cognitive.microsofttranslator.com"
	googleURL     = "https://translation.googleapis.com/language/translate/v2"
)

type HTTPProvider struct {
	Client        *http.Client
	GoogleKey     string // Cloud Translation Basic (v2) API key
	AzureKey      string
	AzureRegion   string // bắt buộc với resource theo vùng (vd southeastasia); trống = resource Global
	AzureEndpoint string // trống = endpoint chung của Azure Translator
	LibreURL      string
	LibreKey      string
	MyMemoryEmail string
	// Set only by tests; requests never choose their upstream URL.
	myMemoryURL string
	googleURL   string
}

func NewHTTPProvider(libreURL, libreKey, email string) *HTTPProvider {
	return &HTTPProvider{Client: &http.Client{Timeout: 5 * time.Second}, LibreURL: strings.TrimRight(libreURL, "/"),
		LibreKey: libreKey, MyMemoryEmail: email, myMemoryURL: myMemoryURL, googleURL: googleURL}
}

// Translate thử lần lượt Google (có key) → Azure (có key) → LibreTranslate (có URL) → MyMemory;
// nhà cung cấp lỗi / sai key / hết hạn mức thì sang cái sau.
func (p *HTTPProvider) Translate(ctx context.Context, source, target, text string) (string, error) {
	for _, try := range []struct {
		name    string
		enabled bool
		call    func(context.Context, string, string, string) (string, error)
	}{{"google", p.GoogleKey != "", p.google}, {"azure", p.AzureKey != "", p.azure}, {"libre", p.LibreURL != "", p.libre}} {
		if !try.enabled {
			continue
		}
		translated, err := try.call(ctx, source, target, text)
		if err == nil {
			return translated, nil
		}
		if ctx.Err() != nil {
			return "", ctx.Err()
		}
		// ponytail: 1 dòng log mỗi câu lỗi; nhà cung cấp hỏng lâu thì log dày, gộp theo phút nếu thành phiền
		log.Printf("translation: %s lỗi, chuyển sang nhà cung cấp sau: %v", try.name, err)
	}
	var result strings.Builder
	for _, part := range splitText(text, 500) {
		body := strings.TrimSpace(part)
		if body == "" {
			result.WriteString(part)
			continue
		}
		translated, err := p.myMemory(ctx, source, target, body)
		if err != nil {
			return "", err
		}
		start := len(part) - len(strings.TrimLeftFunc(part, unicode.IsSpace))
		end := len(strings.TrimRightFunc(part, unicode.IsSpace))
		result.WriteString(part[:start])
		result.WriteString(translated)
		result.WriteString(part[end:])
	}
	return result.String(), nil
}

// Google Cloud Translation Basic (v2): https://cloud.google.com/translate/docs/reference/rest/v2/translate
// Key gửi bằng header X-goog-api-key (không nằm trong URL / log). format=text: kết quả là chữ thường, không thoát HTML.
func (p *HTTPProvider) google(ctx context.Context, source, target, text string) (string, error) {
	body, _ := json.Marshal(map[string]any{"q": []string{text}, "source": googleLanguage(source), "target": googleLanguage(target), "format": "text"})
	req, err := http.NewRequestWithContext(ctx, http.MethodPost, p.googleURL, bytes.NewReader(body))
	if err != nil {
		return "", err
	}
	req.Header.Set("Content-Type", "application/json; charset=utf-8")
	req.Header.Set("X-goog-api-key", p.GoogleKey)
	var response struct {
		Data struct {
			Translations []struct {
				Text string `json:"translatedText"`
			} `json:"translations"`
		} `json:"data"`
	}
	if err = p.call(req, &response); err != nil {
		return "", err
	}
	if len(response.Data.Translations) != 1 || strings.TrimSpace(response.Data.Translations[0].Text) == "" {
		return "", errors.New("translation provider unavailable")
	}
	return response.Data.Translations[0].Text, nil
}

// Mã ngôn ngữ của Google v2: vi, en, ja, zh-CN (giản thể) / zh-TW (phồn thể), pt (Brazil) / pt-PT.
func googleLanguage(code string) string {
	tag := language.Make(code)
	base, _, region := tag.Raw()
	switch base.String() {
	case "zh":
		if script, _ := tag.Script(); script.String() == "Hant" {
			return "zh-TW"
		}
		return "zh-CN"
	case "pt":
		if region.String() == "PT" {
			return "pt-PT"
		}
		return "pt"
	}
	return base.String()
}

// Azure AI Translator v3: https://learn.microsoft.com/azure/ai-services/translator/text-translation/reference/v3/translate
// Lỗi key / hết hạn mức gói F0 (401, 403, 429) trả lỗi để Translate chuyển sang nhà cung cấp sau.
func (p *HTTPProvider) azure(ctx context.Context, source, target, text string) (string, error) {
	endpoint := strings.TrimRight(p.AzureEndpoint, "/")
	if endpoint == "" {
		endpoint = azureEndpoint
	}
	q := url.Values{"api-version": {"3.0"}, "from": {azureLanguage(source)}, "to": {azureLanguage(target)}, "textType": {"plain"}}
	body, _ := json.Marshal([]map[string]string{{"Text": text}})
	req, err := http.NewRequestWithContext(ctx, http.MethodPost, endpoint+"/translate?"+q.Encode(), bytes.NewReader(body))
	if err != nil {
		return "", err
	}
	req.Header.Set("Content-Type", "application/json; charset=UTF-8")
	req.Header.Set("Ocp-Apim-Subscription-Key", p.AzureKey)
	if p.AzureRegion != "" {
		req.Header.Set("Ocp-Apim-Subscription-Region", p.AzureRegion)
	}
	var response []struct {
		Translations []struct {
			Text string `json:"text"`
		} `json:"translations"`
	}
	if err = p.call(req, &response); err != nil {
		return "", err
	}
	if len(response) != 1 || len(response[0].Translations) != 1 || strings.TrimSpace(response[0].Translations[0].Text) == "" {
		return "", errors.New("translation provider unavailable")
	}
	return response[0].Translations[0].Text, nil
}

// Mã ngôn ngữ của Azure: vi, en, ja, zh-Hans / zh-Hant; tiếng Bồ "pt" là bản Brazil, "pt-pt" là bản Bồ Đào Nha.
func azureLanguage(code string) string {
	base, _, region := language.Make(code).Raw()
	if base.String() == "pt" {
		if region.String() == "PT" {
			return "pt-pt"
		}
		return "pt"
	}
	return libreLanguage(code)
}

func (p *HTTPProvider) libre(ctx context.Context, source, target, text string) (string, error) {
	body, _ := json.Marshal(map[string]string{"q": text, "source": libreLanguage(source), "target": libreLanguage(target), "format": "text", "api_key": p.LibreKey})
	req, err := http.NewRequestWithContext(ctx, http.MethodPost, p.LibreURL+"/translate", bytes.NewReader(body))
	if err != nil {
		return "", err
	}
	req.Header.Set("Content-Type", "application/json")
	var response struct {
		Text  string `json:"translatedText"`
		Error string `json:"error"`
	}
	if err = p.call(req, &response); err != nil {
		return "", err
	}
	if response.Error != "" || strings.TrimSpace(response.Text) == "" {
		return "", errors.New("translation provider unavailable")
	}
	return response.Text, nil // LibreTranslate format=text returns literal text.
}

// LibreTranslate expects model language codes rather than Android locale tags.
// Preserve its distinct Chinese scripts and Brazilian Portuguese model aliases:
// https://github.com/LibreTranslate/LibreTranslate/blob/main/libretranslate/language.py
func libreLanguage(code string) string {
	tag := language.Make(code)
	base, _, region := tag.Raw()
	if base.String() == "zh" {
		script, _ := tag.Script() // Infers Hant for zh-TW / zh-HK as well.
		if script.String() == "Hant" {
			return "zh-Hant"
		}
		return "zh-Hans"
	}
	if base.String() == "pt" && region.String() == "BR" {
		return "pt-BR"
	}
	return base.String()
}

func (p *HTTPProvider) myMemory(ctx context.Context, source, target, text string) (string, error) {
	u, err := url.Parse(p.myMemoryURL)
	if err != nil {
		return "", err
	}
	q := u.Query()
	q.Set("q", text)
	q.Set("langpair", source+"|"+target)
	q.Set("mt", "1")
	if p.MyMemoryEmail != "" {
		q.Set("de", p.MyMemoryEmail)
	}
	u.RawQuery = q.Encode()
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, u.String(), nil)
	if err != nil {
		return "", err
	}
	var response struct {
		Data struct {
			Text string `json:"translatedText"`
		} `json:"responseData"`
		Status json.RawMessage `json:"responseStatus"`
		Quota  json.RawMessage `json:"quotaFinished"`
	}
	if err = p.call(req, &response); err != nil {
		return "", err
	}
	status := strings.Trim(string(response.Status), "\"")
	quota := strings.Trim(string(response.Quota), "\"")
	text = html.UnescapeString(response.Data.Text)
	upper := strings.ToUpper(strings.TrimSpace(text))
	if status != "200" || quota == "true" || quota == "1" || upper == "" ||
		strings.HasPrefix(upper, "MYMEMORY WARNING") || strings.HasPrefix(upper, "QUERY LENGTH LIMIT") ||
		strings.HasPrefix(upper, "NO QUERY SPECIFIED") || strings.HasPrefix(upper, "INVALID LANGUAGE PAIR") {
		return "", errors.New("translation provider unavailable")
	}
	return text, nil
}

func (p *HTTPProvider) call(req *http.Request, out any) error {
	req.Header.Set("Accept", "application/json")
	response, err := p.Client.Do(req)
	if err != nil {
		return err
	}
	defer response.Body.Close()
	if response.StatusCode != http.StatusOK {
		// lý do của nhà cung cấp (vd Google: BILLING_DISABLED, API chưa bật) để biết vì sao phải lùi; không chứa key
		detail, _ := io.ReadAll(io.LimitReader(response.Body, 300))
		return fmt.Errorf("translation provider unavailable: HTTP %d %s", response.StatusCode, strings.Join(strings.Fields(string(detail)), " "))
	}
	return json.NewDecoder(io.LimitReader(response.Body, 128*1024)).Decode(out)
}

// splitText preserves every input byte and never splits a UTF-8 code point.
// Prefer sentence/word boundaries; languages without spaces use a rune boundary.
func splitText(text string, limit int) []string {
	var parts []string
	for len(text) > limit {
		cut := limit
		for !utf8.RuneStart(text[cut]) {
			cut--
		}
		word, sentence := 0, 0
		for i, r := range text[:cut] {
			next := i + utf8.RuneLen(r)
			if unicode.IsSpace(r) {
				word = next
			}
			if strings.ContainsRune(".!?。！？\n", r) {
				sentence = next
			}
		}
		if sentence >= cut/2 {
			cut = sentence
		} else if word > 0 {
			cut = word
		}
		parts = append(parts, text[:cut])
		text = text[cut:]
	}
	if text != "" {
		parts = append(parts, text)
	}
	return parts
}

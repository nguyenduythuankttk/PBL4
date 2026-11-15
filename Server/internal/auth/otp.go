package auth

import (
	"crypto/rand"
	"crypto/subtle"
	"errors"
	"fmt"
	"log"
	"math/big"
	"mime"
	"net/smtp"
	"sync"
	"time"

	"github.com/nguyenduythuankttk/PBL4/server/config"
)

// Xác thực email lúc đăng ký: POST /auth/register/otp gửi mã 6 số tới email,
// POST /auth/register phải kèm đúng mã đó mới tạo tài khoản.

const (
	otpTTL         = 10 * time.Minute
	otpResendAfter = time.Minute // mỗi email chỉ được xin mã mới sau khoảng này
	otpMaxAttempts = 5           // nhập sai quá số lần này thì mã bị huỷ, phải xin mã mới
	maxOTPs        = 10_000
)

var (
	ErrInvalidOTP = errors.New("invalid or expired otp")
	ErrOTPTooSoon = errors.New("otp requested too recently")
)

type otpEntry struct {
	code     string
	sentAt   time.Time
	attempts int
}

// ponytail: lưu trong RAM như mobileFlows nên chỉ đúng khi chạy 1 instance; nhiều instance thì chuyển sang DB/Redis.
type otpStore struct {
	mu sync.Mutex
	m  map[string]*otpEntry
}

func (s *otpStore) issue(email string, now time.Time) (string, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	if e, ok := s.m[email]; ok && now.Sub(e.sentAt) < otpResendAfter {
		return "", ErrOTPTooSoon
	}
	for k, e := range s.m {
		if now.Sub(e.sentAt) > otpTTL {
			delete(s.m, k)
		}
	}
	if len(s.m) >= maxOTPs {
		return "", ErrOTPTooSoon
	}
	n, err := rand.Int(rand.Reader, big.NewInt(1_000_000))
	if err != nil {
		return "", err
	}
	code := fmt.Sprintf("%06d", n)
	s.m[email] = &otpEntry{code: code, sentAt: now}
	return code, nil
}

func (s *otpStore) drop(email string) {
	s.mu.Lock()
	defer s.mu.Unlock()
	delete(s.m, email)
}

// check đúng mã thì xoá luôn (mỗi mã dùng 1 lần). Mã bị khoá vẫn giữ lại tới hết hạn để không né được thời gian chờ gửi lại.
func (s *otpStore) check(email, code string, now time.Time) bool {
	s.mu.Lock()
	defer s.mu.Unlock()
	e, ok := s.m[email]
	if !ok || e.attempts >= otpMaxAttempts || now.Sub(e.sentAt) > otpTTL {
		return false
	}
	if subtle.ConstantTimeCompare([]byte(e.code), []byte(code)) == 1 {
		delete(s.m, email)
		return true
	}
	e.attempts++
	return false
}

func sendOTPMail(m config.SMTPConfig, to, code string) error {
	if m.Host == "" {
		log.Printf("OTP cho %s: %s (chưa cấu hình SMTP_HOST nên chỉ in ra log)", to, code)
		return nil
	}
	msg := "From: " + m.From + "\r\n" +
		"To: " + to + "\r\n" +
		"Subject: " + mime.QEncoding.Encode("utf-8", "Mã xác thực email") + "\r\n" +
		"MIME-Version: 1.0\r\n" +
		"Content-Type: text/plain; charset=UTF-8\r\n" +
		"Content-Transfer-Encoding: 8bit\r\n\r\n" +
		"Mã xác thực của bạn là " + code + ". Mã có hiệu lực trong 10 phút.\r\n" +
		"Nếu bạn không yêu cầu mã này, hãy bỏ qua email này.\r\n" // dùng chung cho đăng ký và đổi email
	// ponytail: smtp.SendMail không có timeout, SMTP treo thì request treo theo; cần thì tự Dial với deadline.
	return smtp.SendMail(m.Host+":"+m.Port, smtp.PlainAuth("", m.User, m.Password, m.Host), m.From, []string{to}, []byte(msg))
}

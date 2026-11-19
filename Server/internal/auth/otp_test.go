package auth

import (
	"errors"
	"net"
	"testing"
	"time"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
)

// Mỗi email: gửi lại sau ≥ 60 giây, tối đa 5 mã / giờ (tính theo địa chỉ nhận, kể cả mã đổi email của người khác).
func TestOTPRateLimit(t *testing.T) {
	s := newOTPStore()
	t0 := time.Now()
	for i := 0; i < otpPerHour; i++ {
		if _, err := s.issue("dk@x.vn", "DK@x.vn", t0.Add(time.Duration(i)*61*time.Second)); err != nil {
			t.Fatalf("lan %d: %v", i+1, err)
		}
	}
	if _, err := s.issue("dk@x.vn", "dk@x.vn", t0.Add(4*61*time.Second+30*time.Second)); !errors.Is(err, ErrOTPTooSoon) {
		t.Fatalf("chua du 60 giay: %v, muon ErrOTPTooSoon", err)
	}
	if _, err := s.issue("dk@x.vn", "dk@x.vn", t0.Add(6*61*time.Second)); !errors.Is(err, ErrTooManyRequests) {
		t.Fatalf("lan 6 trong 1 gio: %v, muon ErrTooManyRequests", err)
	}
	if _, err := s.issue("user-2|dk@x.vn", "dk@x.vn", t0.Add(7*61*time.Second)); !errors.Is(err, ErrTooManyRequests) {
		t.Fatalf("doi email ve cung dia chi: %v, muon ErrTooManyRequests", err)
	}
	if _, err := s.issue("dk@x.vn", "dk@x.vn", t0.Add(time.Hour+time.Second)); err != nil {
		t.Fatalf("ma dau tien qua 1 gio thi duoc gui tiep: %v", err)
	}
}

// SMTP treo (nhận kết nối nhưng không trả lời): API xin mã vẫn trả ngay, mail gửi ở goroutine riêng.
func TestOTPSendDoesNotWaitForSMTP(t *testing.T) {
	ln, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { ln.Close() })
	go func() {
		for {
			conn, err := ln.Accept()
			if err != nil {
				return
			}
			t.Cleanup(func() { conn.Close() })
		}
	}()
	host, port, _ := net.SplitHostPort(ln.Addr().String())
	_, db := newTestService(t)
	jwt := config.JWTConfig{Secert: "test", Access: time.Minute, Refesh: time.Hour}
	svc := NewService(NewRepository(db), user.NewRepository(db), jwt, nil,
		config.SMTPConfig{Host: host, Port: port, From: "pbl4@x.vn"})

	start := time.Now()
	if err := svc.SendRegisterOTP("cham@x.vn"); err != nil {
		t.Fatal(err)
	}
	if d := time.Since(start); d > 300*time.Millisecond {
		t.Fatalf("API xin ma mat %v, muon < 300ms", d)
	}
}

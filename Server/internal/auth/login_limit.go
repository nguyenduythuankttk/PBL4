package auth

import (
	"sync"
	"time"
)

// Chặn dò mật khẩu (N5-H3): sai 5 lần trong 15 phút với cùng (IP + email) thì POST /auth/login trả
// 429 "too many requests", kể cả khi lần sau nhập đúng, tới khi lần sai cũ nhất quá 15 phút. Đúng mật khẩu thì xoá đếm.
// ponytail: đếm trong RAM của 1 server, khởi động lại là mất đếm; chạy nhiều instance thì chuyển sang Redis.
const (
	loginMaxFails = 5
	loginWindow   = 15 * time.Minute
	maxLoginKeys  = 100_000 // quá số khoá này thì dọn khoá cũ, tránh ai đó gửi email ngẫu nhiên làm đầy RAM
)

type loginLimiter struct {
	mu    sync.Mutex
	fails map[string][]time.Time
	now   func() time.Time
}

func newLoginLimiter() *loginLimiter {
	return &loginLimiter{fails: map[string][]time.Time{}, now: time.Now}
}

// recent: các lần sai còn trong cửa sổ 15 phút (gọi khi đang giữ mu)
func (l *loginLimiter) recent(key string, now time.Time) []time.Time {
	var out []time.Time
	for _, t := range l.fails[key] {
		if now.Sub(t) < loginWindow {
			out = append(out, t)
		}
	}
	return out
}

func (l *loginLimiter) blocked(key string) bool {
	l.mu.Lock()
	defer l.mu.Unlock()
	return len(l.recent(key, l.now())) >= loginMaxFails
}

func (l *loginLimiter) fail(key string) {
	l.mu.Lock()
	defer l.mu.Unlock()
	now := l.now()
	if len(l.fails) >= maxLoginKeys {
		for k := range l.fails {
			if len(l.recent(k, now)) == 0 {
				delete(l.fails, k)
			}
		}
	}
	l.fails[key] = append(l.recent(key, now), now)
}

func (l *loginLimiter) reset(key string) {
	l.mu.Lock()
	defer l.mu.Unlock()
	delete(l.fails, key)
}

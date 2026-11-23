package store

import (
	"testing"
	"time"
)

func TestNextScanIsNextMonday3AM(t *testing.T) {
	at := func(day, hour, min int) time.Time { return time.Date(2026, 11, day, hour, min, 0, 0, time.Local) } // 23/11/2026 là thứ Hai
	for _, tc := range []struct{ now, want time.Time }{
		{at(23, 2, 59), at(23, 3, 0)}, // thứ Hai trước 3 giờ: chạy luôn hôm đó
		{at(23, 3, 0), at(30, 3, 0)},  // đúng 3 giờ: lượt này vừa chạy, hẹn tuần sau
		{at(25, 12, 0), at(30, 3, 0)}, // thứ Tư
		{at(29, 23, 0), at(30, 3, 0)}, // Chủ nhật
	} {
		if got := nextScan(tc.now); !got.Equal(tc.want) {
			t.Errorf("nextScan(%v) = %v, want %v", tc.now, got, tc.want)
		}
	}
}

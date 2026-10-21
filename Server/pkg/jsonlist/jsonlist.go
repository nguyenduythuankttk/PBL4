// Package jsonlist lưu danh sách chuỗi (vd link ảnh) thành JSON trong 1 cột TEXT.
package jsonlist

import (
	"database/sql/driver"
	"encoding/json"
	"fmt"
)

type Strings []string

func (s Strings) Value() (driver.Value, error) {
	b, err := json.Marshal(s.orEmpty())
	return string(b), err
}

func (s *Strings) Scan(v any) error {
	switch x := v.(type) {
	case nil:
		*s = Strings{}
		return nil
	case []byte:
		return json.Unmarshal(x, s)
	case string:
		return json.Unmarshal([]byte(x), s)
	}
	return fmt.Errorf("jsonlist: cannot scan %T", v)
}

// MarshalJSON: dòng cũ (cột NULL) vẫn trả [] thay vì null
func (s Strings) MarshalJSON() ([]byte, error) { return json.Marshal(s.orEmpty()) }

func (s Strings) orEmpty() []string {
	if s == nil {
		return []string{}
	}
	return s
}

# Hướng dẫn module device + scan: 1 ESP32-CAM dùng chung cho nhiều người qua QR code

> **Đã kiểm chứng:** toàn bộ code dưới đây đã được ghép vào một bản sao thư mục `Server` hiện tại, chạy `go build ./...`, `go vet`, rồi chạy 55 ca test API trên MySQL (database tạm, đã xoá sau khi test) với một service AI giả. Tất cả đều pass.
>
> Code viết theo **style hiện tại của repo** (mỗi module có `respondError` riêng, lỗi khai báo bằng `errors.New`, phân trang như module store), nên dán vào là build được — không cần `pkg/apperr` hay `httpx.BindJSON` như file docx.

## 1. Ý tưởng

- Mỗi ESP32-CAM là một `Device` có **một chủ** (người tạo). ESP32 không đăng nhập bằng email/mật khẩu được, nên nó gửi **device key** trong header `X-Device-Key`.
- Chủ bấm "Chia sẻ" → server sinh một **mã chia sẻ** ngẫu nhiên, hết hạn sau 10 phút → app của chủ vẽ mã đó thành QR.
- Người khác mở app, quét QR → app gửi mã lên `POST /devices/join` → người đó thành **thành viên** (bảng `device_members`).
- ESP32 chụp ảnh → `POST /devices/scans` → scan được lưu với `user_id = chủ thiết bị` và `device_id = thiết bị`. Mọi thành viên xem được scan đó, nhưng **chỉ những scan chụp sau lúc họ tham gia**.

```
 App chủ (A)                  Server                          App B, C ...          ESP32-CAM
 ───────────                  ──────                          ────────────          ─────────
 POST /devices ─────────────▶ tạo Device + device key
               ◀───────────── device_key (chỉ trả 1 lần) ── nạp vào firmware ──────────▶
 POST /devices/1/share ─────▶ sinh code, lưu hash, hạn 10 phút
               ◀───────────── qr_content
 hiện QR ·······················(B, C quét QR)·········▶ POST /devices/join {code}
                              thêm vào device_members ◀──────┘
                                                                          POST /devices/scans
                              lưu Scan(user=A, device=1) ◀────────────── X-Device-Key + JPEG
                              GET /scans?device_id=1 ◀──── A, B, C đều xem được
```

## 2. Thiết kế dữ liệu

| Bảng | Cột chính | Ghi chú |
|---|---|---|
| `devices` | `device_id`, `owner_id`, `name`, `key_hash` (unique), `share_code_hash` (unique, NULL được), `share_expires_at`, `last_seen_at` | Chỉ lưu SHA-256 của device key và của mã chia sẻ |
| `device_members` | khoá chính (`device_id`, `user_id`), `created_at` | `created_at` = lúc tham gia. Xoá thiết bị thì tự xoá theo (ON DELETE CASCADE) |
| `scans` | thêm `device_id` (NULL nếu upload từ app) | `user_id` của scan từ ESP32 = chủ thiết bị |

Vì sao thiết kế như vậy:

- **Chủ không nằm trong `device_members`.** Quyền chủ kiểm tra bằng `devices.owner_id`, nên không có hai chỗ cùng lưu "ai là chủ" (dễ lệch nhau).
- **Chỉ lưu hash** của device key và mã chia sẻ (giống refresh token ở module auth). Lộ database cũng không lộ key hay QR.
- **Mỗi thiết bị chỉ có một mã chia sẻ còn hiệu lực.** Tạo QR mới thì QR cũ hết hiệu lực. Trong 10 phút đó, nhiều người quét cùng một QR được.
- **Scan từ ESP32 gán `user_id` = chủ.** Xoá thiết bị thì chủ vẫn giữ lịch sử scan, còn thành viên mất quyền xem (bảng `device_members` bị xoá theo).
- **Thành viên chỉ thấy scan chụp từ lúc tham gia** (`dm.created_at <= scans.created_at`), nên người mới vào không xem được ảnh cũ.

## 3. Phân quyền

| Hành động | Chủ | Thành viên | Người ngoài |
|---|---|---|---|
| Xem thiết bị, danh sách thành viên | ✔ | ✔ | 404 |
| Tạo / huỷ QR chia sẻ | ✔ | 403 | 404 |
| Xoá thiết bị | ✔ | 403 | 404 |
| Xoá thành viên khác | ✔ | 403 | 404 |
| Tự rời thiết bị | 400 (muốn bỏ thì xoá thiết bị) | ✔ | 404 |
| Xem scan do thiết bị chụp | ✔ tất cả | ✔ từ lúc tham gia | 404 |
| Xác nhận món (`/confirm`) | ✔ | ✔ (ai xác nhận sau thì ghi đè) | 404 |

Người ngoài nhận 404 chứ không phải 403, để không lộ id thiết bị hay scan nào đang tồn tại.

## 4. API

Tất cả nằm sau `/api/v1`. Route ghi "JWT" cần header `Authorization: Bearer <access_token>`.

| Method | Đường dẫn | Quyền | Mô tả |
|---|---|---|---|
| POST | `/devices` | JWT | Tạo thiết bị → 201, trả `device_key` (chỉ 1 lần) |
| GET | `/devices` | JWT | Thiết bị mình sở hữu + được chia sẻ (có `role`) |
| GET | `/devices/:id` | JWT, chủ/thành viên | Chi tiết thiết bị |
| DELETE | `/devices/:id` | JWT, chủ | Xoá thiết bị (key + thành viên hết hiệu lực) → 204 |
| POST | `/devices/:id/share` | JWT, chủ | Tạo QR → `{code, qr_content, expires_at}` |
| DELETE | `/devices/:id/share` | JWT, chủ | Huỷ QR đang hiện → 204 |
| POST | `/devices/join` | JWT | Quét QR: body `{"code": "..."}` (gửi nguyên nội dung QR cũng được) |
| GET | `/devices/:id/members` | JWT, chủ/thành viên | Danh sách thành viên |
| DELETE | `/devices/:id/members/:user_id` | JWT | Chủ xoá thành viên, hoặc thành viên tự rời (`user_id` = chính mình) → 204 |
| POST | `/devices/scans?lat=&lng=` | `X-Device-Key` | ESP32 gửi ảnh JPEG thô trong body → 201 |
| POST | `/scans` | JWT | App upload ảnh (multipart: `image`, `lat`, `lng`) → 201 |
| GET | `/scans?page=&size=&device_id=` | JWT | Scan của mình + scan từ thiết bị được chia sẻ; lọc 1 thiết bị bằng `device_id` |
| GET | `/scans/:id` | JWT | Chi tiết 1 scan |
| POST | `/scans/:id/confirm` | JWT | Chọn món đúng: `{"food_id": 1}` |

Ví dụ response của `POST /devices/1/share`:

```json
{
  "code": "9eabcbc04bf75ac790a418989e86a632",
  "qr_content": "pbl4://devices/join?code=9eabcbc04bf75ac790a418989e86a632",
  "expires_at": "2026-10-02T00:51:14.4+07:00"
}
```

Ví dụ response của `GET /devices/1/members`:

```json
[
  { "user_id": "ae0776b0-...", "user_name": "alice", "avatar": null, "joined_at": "2026-10-02T00:41:14.474+07:00" },
  { "user_id": "692853e6-...", "user_name": "bob",   "avatar": null, "joined_at": "2026-10-02T00:41:14.516+07:00" }
]
```

## 5. Thứ tự làm

1. Thêm `UPLOAD_DIR`, `AI_URL` vào `.env.example` và `.env`, thêm 2 field vào `config/config.go` (mục 6.1).
2. `internal/food/repository.go`: thêm `FindByLabels`, `FindByIDs` (mục 6.1).
3. `pkg/storage/storage.go`, `pkg/aiclient/aiclient.go` (mục 6.2).
4. Module device: `model.go` → `dto.go` → `repository.go` → `service.go` → `handler.go`, rồi `routes/app/device.go` (mục 6.3).
5. Module scan: `model.go` (chỉ thêm `DeviceID`) → `dto.go` → `repository.go` → `service.go` → `handler.go`, rồi `routes/app/scan.go` (mục 6.4).
6. `routes/routes.go`, `routes/app/app.go` và `cmd/api/main.go`: đăng ký route + AutoMigrate (mục 6.1).
7. Chạy `go build ./...`, rồi `go run ./cmd/api` và test (mục 9).

So với mục 13 trong file docx: `Device.UserID` đổi thành `OwnerID`, thêm mã chia sẻ và bảng `DeviceMember`, `RequireKey` gắn `OwnerID` vào context.

## 6. Code

### 6.1 Sửa file có sẵn

**`Server/.env.example`** (và `.env`): thêm vào cuối

```env
UPLOAD_DIR=uploads
AI_URL=http://localhost:8000
```

**`Server/config/config.go`**: thêm 2 field vào `Config` và 2 dòng trong `Load()`

```go
type Config struct{
	Port string
	DB DBConfig
	JWT JWTConfig
	OAuth OAuthConfig
	UploadDir string // thư mục lưu ảnh scan, public tại /uploads
	AIURL     string // địa chỉ service AI nhận diện món
}
```

```go
		// ... trong return &Config{ ... }, ngay sau khối OAuth
		UploadDir: getENV("UPLOAD_DIR", "uploads"),
		AIURL:     getENV("AI_URL", "http://localhost:8000"),
	}
```

**`Server/routes/routes.go`**: thêm dòng `r.Static` ngay trước `api := ...`

```go
	r.Static("/uploads", cfg.UploadDir) // ảnh scan: /uploads/<file>
	api := r.Group("/api/v1")
```

**`Server/routes/app/app.go`**: device và scan là route của app mobile (và ESP32), nên đăng ký ở đây chứ không phải trong `routes/admin/`

```go
	registerFood(api, db)
	registerMenu(api, db)
	registerDevice(api, db, cfg)
	registerScan(api, db, cfg)
```

**`Server/cmd/api/main.go`**: import `internal/device`, `internal/scan` rồi thêm vào AutoMigrate

```go
		&menu.Menu{},
		&device.Device{}, &device.DeviceMember{},
		&scan.Scan{}, &scan.ScanResult{},
```

**`Server/internal/food/repository.go`**: thêm vào cuối file

```go
// FindByLabels dùng cho module scan: đổi label AI trả về thành món ăn
func (r *Reponsitory) FindByLabels(labels []string) ([]Food, error) {
	var foods []Food
	if len(labels) == 0 {
		return foods, nil
	}
	err := r.db.Where("label IN ?", labels).Find(&foods).Error
	return foods, err
}

// FindByIDs lấy nhiều món trong 1 query (module scan cần tên món cho kết quả)
func (r *Reponsitory) FindByIDs(ids []uint) ([]Food, error) {
	var foods []Food
	if len(ids) == 0 {
		return foods, nil
	}
	err := r.db.Where("food_id IN ?", ids).Find(&foods).Error
	return foods, err
}
```

### 6.2 Package dùng chung

**`Server/pkg/storage/storage.go`**

```go
package storage

import (
	"io"
	"os"
	"path/filepath"

	"github.com/google/uuid"
)

// Local lưu file vào 1 thư mục trên server, public qua r.Static("/uploads", dir)
type Local struct {
	dir string
}

func NewLocal(dir string) (*Local, error) {
	if err := os.MkdirAll(dir, 0o755); err != nil {
		return nil, err
	}
	return &Local{dir: dir}, nil
}

// Save ghi dữ liệu ra file mới (tên ngẫu nhiên + ext).
// Trả url để lưu DB / trả client, path để đọc lại file trên server.
func (s *Local) Save(r io.Reader, ext string) (url, path string, err error) {
	name := uuid.NewString() + ext
	path = filepath.Join(s.dir, name)

	f, err := os.Create(path)
	if err != nil {
		return "", "", err
	}
	if _, err := io.Copy(f, r); err != nil {
		f.Close()
		os.Remove(path)
		return "", "", err
	}
	if err := f.Close(); err != nil {
		os.Remove(path)
		return "", "", err
	}
	return "/uploads/" + name, path, nil
}

func (s *Local) Remove(path string) error {
	return os.Remove(path)
}
```

**`Server/pkg/aiclient/aiclient.go`** — giao tiếp với service AI là giả định (`POST {AI_URL}/predict`, form-data field `file`, trả `{"predictions":[{"label","confidence"}]}`). Nhóm AI dùng format khác thì chỉ sửa file này.

```go
package aiclient

import (
	"bytes"
	"context"
	"encoding/json"
	"fmt"
	"io"
	"mime/multipart"
	"net/http"
	"os"
	"path/filepath"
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
		http:    &http.Client{Timeout: 30 * time.Second},
	}
}

// Predict gửi ảnh sang service AI: POST {baseURL}/predict, form-data field "file".
// Service AI trả về: {"predictions": [{"label": "pho_bo", "confidence": 0.92}, ...]}
func (c *Client) Predict(ctx context.Context, imagePath string) ([]Prediction, error) {
	f, err := os.Open(imagePath)
	if err != nil {
		return nil, err
	}
	defer f.Close()

	var body bytes.Buffer
	w := multipart.NewWriter(&body)
	part, err := w.CreateFormFile("file", filepath.Base(imagePath))
	if err != nil {
		return nil, err
	}
	if _, err := io.Copy(part, f); err != nil {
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
```

### 6.3 Module device

**`Server/internal/device/model.go`**

```go
package device

import (
	"time"

	"github.com/google/uuid"
)

// Device là ESP32-CAM. ESP32 không đăng nhập bằng JWT mà gửi device key trong header X-Device-Key;
// DB chỉ lưu hash của key.
type Device struct {
	DeviceID uint      `gorm:"primaryKey"`
	OwnerID  uuid.UUID `gorm:"type:char(36);not null;index"`
	Name     string    `gorm:"type:varchar(100);not null"`
	KeyHash  string    `gorm:"type:char(64);not null;uniqueIndex"` // sha256 dạng hex
	// mã chia sẻ nằm trong QR code; mỗi thiết bị chỉ có 1 mã còn hiệu lực
	ShareCodeHash  *string `gorm:"type:char(64);uniqueIndex"`
	ShareExpiresAt *time.Time
	LastSeenAt     *time.Time
	CreatedAt      time.Time
	UpdatedAt      time.Time
	Members        []DeviceMember `gorm:"foreignKey:DeviceID;references:DeviceID;constraint:OnDelete:CASCADE"`
}

// DeviceMember là user được chia sẻ thiết bị (đã quét QR). Chủ thiết bị không nằm trong bảng này.
type DeviceMember struct {
	DeviceID  uint      `gorm:"primaryKey"`
	UserID    uuid.UUID `gorm:"type:char(36);primaryKey;index"`
	CreatedAt time.Time // lúc tham gia: chỉ xem được scan chụp từ thời điểm này
}
```

**`Server/internal/device/dto.go`**

```go
package device

import (
	"time"

	"github.com/google/uuid"
)

const (
	RoleOwner  = "owner"
	RoleMember = "member"
)

type CreateRequest struct {
	Name string `json:"name" binding:"required,max=100"`
}

// JoinRequest: app quét QR rồi gửi code lên (gửi nguyên nội dung QR cũng được)
type JoinRequest struct {
	Code string `json:"code" binding:"required"`
}

type Response struct {
	DeviceID   uint       `json:"device_id"`
	Name       string     `json:"name"`
	OwnerID    uuid.UUID  `json:"owner_id"`
	Role       string     `json:"role"` // quyền của user đang gọi API: owner | member
	LastSeenAt *time.Time `json:"last_seen_at"`
	CreatedAt  time.Time  `json:"created_at"`
}

// CreatedResponse chỉ trả 1 lần lúc tạo: chủ thiết bị nạp DeviceKey vào firmware ESP32.
type CreatedResponse struct {
	Response
	DeviceKey string `json:"device_key"`
}

// ShareResponse: app của chủ thiết bị vẽ QRContent thành QR code cho người khác quét.
type ShareResponse struct {
	Code      string    `json:"code"`
	QRContent string    `json:"qr_content"`
	ExpiresAt time.Time `json:"expires_at"`
}

type MemberResponse struct {
	UserID   uuid.UUID `json:"user_id"`
	UserName string    `json:"user_name"`
	Avatar   *string   `json:"avatar"`
	JoinedAt time.Time `json:"joined_at"`
}
```

**`Server/internal/device/repository.go`**

```go
package device

import (
	"time"

	"github.com/google/uuid"
	"gorm.io/gorm"
	"gorm.io/gorm/clause"
)

type Repository struct {
	db *gorm.DB
}

func NewRepository(db *gorm.DB) *Repository {
	return &Repository{db: db}
}

func (r *Repository) Create(d *Device) error {
	return r.db.Create(d).Error
}

func (r *Repository) FindByID(id uint) (*Device, error) {
	var d Device
	if err := r.db.First(&d, id).Error; err != nil {
		return nil, err
	}
	return &d, nil
}

func (r *Repository) FindByKeyHash(hash string) (*Device, error) {
	var d Device
	if err := r.db.Where("key_hash = ?", hash).First(&d).Error; err != nil {
		return nil, err
	}
	return &d, nil
}

// FindByShareCode tìm thiết bị có mã chia sẻ còn hạn
func (r *Repository) FindByShareCode(hash string, now time.Time) (*Device, error) {
	var d Device
	err := r.db.Where("share_code_hash = ? AND share_expires_at > ?", hash, now).First(&d).Error
	if err != nil {
		return nil, err
	}
	return &d, nil
}

// ListByUser: thiết bị user sở hữu + thiết bị được chia sẻ
func (r *Repository) ListByUser(userID uuid.UUID) ([]Device, error) {
	joined := r.db.Model(&DeviceMember{}).Select("device_id").Where("user_id = ?", userID)
	var devices []Device
	err := r.db.Where("owner_id = ? OR device_id IN (?)", userID, joined).
		Order("created_at DESC").Find(&devices).Error
	return devices, err
}

func (r *Repository) Delete(id uint) error {
	// device_members bị xoá theo (ON DELETE CASCADE)
	return r.db.Delete(&Device{}, id).Error
}

// SetShareCode ghi đè mã chia sẻ; truyền nil để thu hồi
func (r *Repository) SetShareCode(id uint, hash *string, expiresAt *time.Time) error {
	return r.db.Model(&Device{}).Where("device_id = ?", id).Updates(map[string]any{
		"share_code_hash":  hash,
		"share_expires_at": expiresAt,
	}).Error
}

func (r *Repository) Touch(id uint) error {
	return r.db.Model(&Device{}).Where("device_id = ?", id).
		UpdateColumn("last_seen_at", time.Now()).Error
}

// ---------- thành viên ----------

func (r *Repository) IsMember(deviceID uint, userID uuid.UUID) (bool, error) {
	var n int64
	err := r.db.Model(&DeviceMember{}).
		Where("device_id = ? AND user_id = ?", deviceID, userID).Count(&n).Error
	return n > 0, err
}

// AddMember: đã là thành viên thì bỏ qua, giữ nguyên thời điểm tham gia cũ (quét lại QR không lỗi)
func (r *Repository) AddMember(m *DeviceMember) error {
	return r.db.Clauses(clause.OnConflict{DoNothing: true}).Create(m).Error
}

func (r *Repository) ListMembers(deviceID uint) ([]MemberResponse, error) {
	var items []MemberResponse
	err := r.db.Table("device_members dm").
		Select("dm.user_id, u.user_name, u.avatar, dm.created_at AS joined_at").
		Joins("JOIN users u ON u.user_id = dm.user_id AND u.deleted_at IS NULL").
		Where("dm.device_id = ?", deviceID).
		Order("dm.created_at").Scan(&items).Error
	return items, err
}

func (r *Repository) RemoveMember(deviceID uint, userID uuid.UUID) error {
	res := r.db.Where("device_id = ? AND user_id = ?", deviceID, userID).Delete(&DeviceMember{})
	if res.Error != nil {
		return res.Error
	}
	if res.RowsAffected == 0 {
		return gorm.ErrRecordNotFound
	}
	return nil
}
```

**`Server/internal/device/service.go`**

```go
package device

import (
	"crypto/rand"
	"crypto/sha256"
	"encoding/hex"
	"errors"
	"strings"
	"time"

	"github.com/google/uuid"
	"gorm.io/gorm"
)

const (
	shareCodeTTL = 10 * time.Minute            // QR hết hạn sau 10 phút
	qrPrefix     = "pbl4://devices/join?code=" // nội dung QR = qrPrefix + code
)

var (
	ErrDeviceNotFound   = errors.New("device not found")
	ErrMemberNotFound   = errors.New("member not found")
	ErrNotOwner         = errors.New("only the device owner can do this")
	ErrInvalidKey       = errors.New("invalid device key")
	ErrInvalidShareCode = errors.New("invalid or expired share code")
	ErrOwnerCannotLeave = errors.New("owner cannot leave the device, delete it instead")
)

type Service struct {
	repo *Repository
}

func NewService(repo *Repository) *Service {
	return &Service{repo: repo}
}

func randomHex(n int) (string, error) {
	b := make([]byte, n)
	if _, err := rand.Read(b); err != nil {
		return "", err
	}
	return hex.EncodeToString(b), nil
}

func hashKey(s string) string {
	sum := sha256.Sum256([]byte(s))
	return hex.EncodeToString(sum[:])
}

func toResponse(d *Device, userID uuid.UUID) Response {
	role := RoleMember
	if d.OwnerID == userID {
		role = RoleOwner
	}
	return Response{
		DeviceID:   d.DeviceID,
		Name:       d.Name,
		OwnerID:    d.OwnerID,
		Role:       role,
		LastSeenAt: d.LastSeenAt,
		CreatedAt:  d.CreatedAt,
	}
}

// access trả thiết bị nếu user là chủ hoặc thành viên; người ngoài coi như không tồn tại (404)
func (s *Service) access(id uint, userID uuid.UUID) (*Device, error) {
	d, err := s.repo.FindByID(id)
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, ErrDeviceNotFound
	}
	if err != nil {
		return nil, err
	}
	if d.OwnerID == userID {
		return d, nil
	}
	ok, err := s.repo.IsMember(id, userID)
	if err != nil {
		return nil, err
	}
	if !ok {
		return nil, ErrDeviceNotFound
	}
	return d, nil
}

// owned chỉ cho chủ thiết bị: thành viên nhận 403, người ngoài 404
func (s *Service) owned(id uint, userID uuid.UUID) (*Device, error) {
	d, err := s.access(id, userID)
	if err != nil {
		return nil, err
	}
	if d.OwnerID != userID {
		return nil, ErrNotOwner
	}
	return d, nil
}

func (s *Service) Create(ownerID uuid.UUID, req *CreateRequest) (*CreatedResponse, error) {
	key, err := randomHex(24)
	if err != nil {
		return nil, err
	}
	d := &Device{OwnerID: ownerID, Name: req.Name, KeyHash: hashKey(key)}
	if err := s.repo.Create(d); err != nil {
		return nil, err
	}
	return &CreatedResponse{Response: toResponse(d, ownerID), DeviceKey: key}, nil
}

func (s *Service) List(userID uuid.UUID) ([]Response, error) {
	devices, err := s.repo.ListByUser(userID)
	if err != nil {
		return nil, err
	}
	items := make([]Response, len(devices))
	for i := range devices {
		items[i] = toResponse(&devices[i], userID)
	}
	return items, nil
}

func (s *Service) Get(id uint, userID uuid.UUID) (*Response, error) {
	d, err := s.access(id, userID)
	if err != nil {
		return nil, err
	}
	res := toResponse(d, userID)
	return &res, nil
}

func (s *Service) Delete(id uint, userID uuid.UUID) error {
	if _, err := s.owned(id, userID); err != nil {
		return err
	}
	return s.repo.Delete(id)
}

// Share tạo mã chia sẻ mới, mã cũ hết hiệu lực. Nhiều người quét cùng 1 QR được cho tới khi hết hạn.
func (s *Service) Share(id uint, userID uuid.UUID) (*ShareResponse, error) {
	if _, err := s.owned(id, userID); err != nil {
		return nil, err
	}
	code, err := randomHex(16)
	if err != nil {
		return nil, err
	}
	hash := hashKey(code)
	expiresAt := time.Now().Add(shareCodeTTL)
	if err := s.repo.SetShareCode(id, &hash, &expiresAt); err != nil {
		return nil, err
	}
	return &ShareResponse{Code: code, QRContent: qrPrefix + code, ExpiresAt: expiresAt}, nil
}

// RevokeShare huỷ QR đang hiển thị; thành viên đã tham gia vẫn giữ nguyên
func (s *Service) RevokeShare(id uint, userID uuid.UUID) error {
	if _, err := s.owned(id, userID); err != nil {
		return err
	}
	return s.repo.SetShareCode(id, nil, nil)
}

// Join: user quét QR, app gửi code lên để trở thành thành viên của thiết bị
func (s *Service) Join(userID uuid.UUID, req *JoinRequest) (*Response, error) {
	code := strings.TrimPrefix(strings.TrimSpace(req.Code), qrPrefix)
	d, err := s.repo.FindByShareCode(hashKey(code), time.Now())
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, ErrInvalidShareCode
	}
	if err != nil {
		return nil, err
	}
	// chủ quét QR của chính mình thì không cần thêm vào danh sách thành viên
	if d.OwnerID != userID {
		if err := s.repo.AddMember(&DeviceMember{DeviceID: d.DeviceID, UserID: userID}); err != nil {
			return nil, err
		}
	}
	res := toResponse(d, userID)
	return &res, nil
}

func (s *Service) Members(id uint, userID uuid.UUID) ([]MemberResponse, error) {
	if _, err := s.access(id, userID); err != nil {
		return nil, err
	}
	return s.repo.ListMembers(id)
}

// RemoveMember: chủ xoá 1 thành viên, hoặc thành viên tự rời (memberID là chính mình)
func (s *Service) RemoveMember(id uint, userID, memberID uuid.UUID) error {
	d, err := s.access(id, userID)
	if err != nil {
		return err
	}
	if memberID == d.OwnerID {
		return ErrOwnerCannotLeave
	}
	if userID != d.OwnerID && userID != memberID {
		return ErrNotOwner
	}
	err = s.repo.RemoveMember(id, memberID)
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return ErrMemberNotFound
	}
	return err
}

// Authenticate tìm thiết bị theo device key và cập nhật thời điểm hoạt động gần nhất
func (s *Service) Authenticate(key string) (*Device, error) {
	if key == "" {
		return nil, ErrInvalidKey
	}
	d, err := s.repo.FindByKeyHash(hashKey(key))
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, ErrInvalidKey
	}
	if err != nil {
		return nil, err
	}
	if err := s.repo.Touch(d.DeviceID); err != nil {
		return nil, err
	}
	return d, nil
}
```

**`Server/internal/device/handler.go`**: `RequireKey` nằm ở package device (không phải package middleware) vì cần `device.Service`. Nếu package middleware import device thì dễ sinh import vòng.

```go
package device

import (
	"errors"
	"log"
	"net/http"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"

	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/httpx"
)

const (
	KeyHeader       = "X-Device-Key" // header ESP32 gửi kèm mỗi request
	ContextDeviceID = "deviceID"
)

type Handler struct {
	svc *Service
}

func NewHandler(svc *Service) *Handler {
	return &Handler{svc: svc}
}

// requireUser đọc user id do middleware.RequireAuth gắn vào; thiếu thì tự trả 401 và báo false
func requireUser(c *gin.Context) (uuid.UUID, bool) {
	id, ok := c.Get(middleware.ContextUserID)
	userID, _ := id.(uuid.UUID)
	if !ok || userID == uuid.Nil {
		c.JSON(http.StatusUnauthorized, gin.H{"error": "unauthorized"})
		return uuid.Nil, false
	}
	return userID, true
}

func respondError(c *gin.Context, err error) {
	switch {
	case errors.Is(err, ErrDeviceNotFound), errors.Is(err, ErrMemberNotFound):
		c.JSON(http.StatusNotFound, gin.H{"error": err.Error()})
	case errors.Is(err, ErrNotOwner):
		c.JSON(http.StatusForbidden, gin.H{"error": err.Error()})
	case errors.Is(err, ErrInvalidKey):
		c.JSON(http.StatusUnauthorized, gin.H{"error": err.Error()})
	case errors.Is(err, ErrInvalidShareCode), errors.Is(err, ErrOwnerCannotLeave):
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
	default:
		log.Printf("device: %v", err)
		c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
	}
}

// RequireKey xác thực ESP32 bằng header X-Device-Key, rồi gắn chủ thiết bị + device id vào context.
// Handler phía sau đọc user như request từ app; scan từ ESP32 thuộc về chủ thiết bị.
func RequireKey(svc *Service) gin.HandlerFunc {
	return func(c *gin.Context) {
		d, err := svc.Authenticate(c.GetHeader(KeyHeader))
		if err != nil {
			respondError(c, err)
			c.Abort()
			return
		}
		c.Set(middleware.ContextUserID, d.OwnerID)
		c.Set(ContextDeviceID, d.DeviceID)
		c.Next()
	}
}

// CurrentDeviceID đọc device id do RequireKey gắn vào (dùng ở module scan)
func CurrentDeviceID(c *gin.Context) uint {
	return c.GetUint(ContextDeviceID)
}

// POST /devices
func (h *Handler) Create(c *gin.Context) {
	userID, ok := requireUser(c)
	if !ok {
		return
	}
	var req CreateRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	res, err := h.svc.Create(userID, &req)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusCreated, res)
}

// GET /devices
func (h *Handler) List(c *gin.Context) {
	userID, ok := requireUser(c)
	if !ok {
		return
	}
	res, err := h.svc.List(userID)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// GET /devices/:id
func (h *Handler) Get(c *gin.Context) {
	userID, ok := requireUser(c)
	if !ok {
		return
	}
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	res, err := h.svc.Get(id, userID)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// DELETE /devices/:id  (chủ thiết bị)
func (h *Handler) Delete(c *gin.Context) {
	userID, ok := requireUser(c)
	if !ok {
		return
	}
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	if err := h.svc.Delete(id, userID); err != nil {
		respondError(c, err)
		return
	}
	c.Status(http.StatusNoContent)
}

// POST /devices/:id/share  (chủ thiết bị) → tạo QR
func (h *Handler) Share(c *gin.Context) {
	userID, ok := requireUser(c)
	if !ok {
		return
	}
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	res, err := h.svc.Share(id, userID)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// DELETE /devices/:id/share  (chủ thiết bị) → huỷ QR
func (h *Handler) RevokeShare(c *gin.Context) {
	userID, ok := requireUser(c)
	if !ok {
		return
	}
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	if err := h.svc.RevokeShare(id, userID); err != nil {
		respondError(c, err)
		return
	}
	c.Status(http.StatusNoContent)
}

// POST /devices/join  → quét QR
func (h *Handler) Join(c *gin.Context) {
	userID, ok := requireUser(c)
	if !ok {
		return
	}
	var req JoinRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	res, err := h.svc.Join(userID, &req)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// GET /devices/:id/members
func (h *Handler) Members(c *gin.Context) {
	userID, ok := requireUser(c)
	if !ok {
		return
	}
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	res, err := h.svc.Members(id, userID)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// DELETE /devices/:id/members/:user_id  → chủ xoá thành viên, hoặc thành viên tự rời
func (h *Handler) RemoveMember(c *gin.Context) {
	userID, ok := requireUser(c)
	if !ok {
		return
	}
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	memberID, err := uuid.Parse(c.Param("user_id"))
	if err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": "invalid user_id"})
		return
	}
	if err := h.svc.RemoveMember(id, userID, memberID); err != nil {
		respondError(c, err)
		return
	}
	c.Status(http.StatusNoContent)
}
```

**`Server/routes/app/device.go`** (file mới)

```go
package app

import (
	"github.com/gin-gonic/gin"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/device"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
)

func registerDevice(rg *gin.RouterGroup, db *gorm.DB, cfg *config.Config) {
	h := device.NewHandler(device.NewService(device.NewRepository(db)))

	devices := rg.Group("/devices", middleware.RequireAuth(cfg))
	{
		devices.POST("", h.Create)
		devices.GET("", h.List)
		devices.POST("/join", h.Join)
		devices.GET("/:id", h.Get)
		devices.DELETE("/:id", h.Delete)
		devices.POST("/:id/share", h.Share)
		devices.DELETE("/:id/share", h.RevokeShare)
		devices.GET("/:id/members", h.Members)
		devices.DELETE("/:id/members/:user_id", h.RemoveMember)
	}
}
```

### 6.4 Module scan

**`Server/internal/scan/model.go`**: chỉ thêm field `DeviceID` (và comment cho `UserID`)

```go
package scan

import (
	"time"

	"github.com/google/uuid"
)

type SourceType string

const (
	ESP32  SourceType = "ESP32"
	UPLOAD SourceType = "Upload"
)

type Scan struct {
	ScanID uint `gorm:"primaryKey"`
	// người sở hữu scan: user upload từ app, hoặc chủ thiết bị nếu ảnh chụp từ ESP32
	UserID uuid.UUID `gorm:"type:char(36);not null;index"`
	// thiết bị đã chụp (nil nếu upload từ app). Thành viên của thiết bị xem được scan này.
	DeviceID        *uint      `gorm:"index"`
	ImageURL        string     `gorm:"type:varchar(512);not null" validate:"required,url"`
	Source          SourceType `gorm:"type:varchar(50);not null" validate:"required,oneof=ESP32 Upload"`
	Latitude        *float64   `validate:"omitempty,latitude"`
	Longitude       *float64   `validate:"omitempty,longitude"`
	ConfirmedFoodID *uint      `gorm:"index"`
	ConfirmedAt     *time.Time
	CreatedAt       time.Time
	ScanResults     []ScanResult `gorm:"foreignKey:ScanID;references:ScanID;constraint:OnDelete:CASCADE"`
}
type ScanResult struct {
	ScanID     uint    `gorm:"primaryKey"`
	Rank       uint    `gorm:"primaryKey"`
	FoodID     uint    `gorm:"not null;index"`
	Confidence float64 `gorm:"not null" validate:"min=0,max=1"`
}
```

**`Server/internal/scan/dto.go`**

```go
package scan

import (
	"io"
	"mime/multipart"
	"time"

	"github.com/google/uuid"
)

const MaxImageSize = 5 << 20 // 5 MB

// UploadForm: POST /scans, Content-Type: multipart/form-data
type UploadForm struct {
	Image *multipart.FileHeader `form:"image" binding:"required"`
	Lat   *float64              `form:"lat"   binding:"omitempty,latitude"`
	Lng   *float64              `form:"lng"   binding:"omitempty,longitude"`
}

// DeviceQuery: POST /devices/scans?lat=&lng=  (body là ảnh JPEG thô)
type DeviceQuery struct {
	Lat *float64 `form:"lat" binding:"omitempty,latitude"`
	Lng *float64 `form:"lng" binding:"omitempty,longitude"`
}

type ListQuery struct {
	Page     int   `form:"page,default=1"  binding:"min=1"`
	Size     int   `form:"size,default=20" binding:"min=1,max=50"`
	DeviceID *uint `form:"device_id"` // chỉ lấy scan của 1 thiết bị
}

type ConfirmRequest struct {
	FoodID uint `json:"food_id" binding:"required"`
}

// CreateInput là dữ liệu handler gom lại (từ app hoặc ESP32) để đưa cho service
type CreateInput struct {
	UserID    uuid.UUID
	DeviceID  *uint
	Source    SourceType
	Image     io.Reader
	Latitude  *float64
	Longitude *float64
}

type ResultItem struct {
	Rank       uint    `json:"rank"`
	FoodID     uint    `json:"food_id"`
	FoodName   string  `json:"food_name"`
	Confidence float64 `json:"confidence"`
}

type Response struct {
	ScanID          uint         `json:"scan_id"`
	UserID          uuid.UUID    `json:"user_id"`
	DeviceID        *uint        `json:"device_id"`
	ImageURL        string       `json:"image_url"`
	Source          SourceType   `json:"source"`
	Latitude        *float64     `json:"latitude"`
	Longitude       *float64     `json:"longitude"`
	ConfirmedFoodID *uint        `json:"confirmed_food_id"`
	ConfirmedAt     *time.Time   `json:"confirmed_at"`
	CreatedAt       time.Time    `json:"created_at"`
	Results         []ResultItem `json:"results"`
}

type ListResponse struct {
	Items []Response `json:"items"`
	Total int64      `json:"total"`
	Page  int        `json:"page"`
	Size  int        `json:"size"`
}
```

**`Server/internal/scan/repository.go`**

```go
package scan

import (
	"time"

	"github.com/google/uuid"
	"gorm.io/gorm"
	"gorm.io/gorm/clause"
)

type Repository struct {
	db *gorm.DB
}

func NewRepository(db *gorm.DB) *Repository {
	return &Repository{db: db}
}

// Create lưu scan và toàn bộ ScanResults (GORM tự insert association)
func (r *Repository) Create(s *Scan) error {
	return r.db.Create(s).Error
}

// preloadResults: "rank" là từ khoá của MySQL 8+, phải để GORM tự quote tên cột
func preloadResults(db *gorm.DB) *gorm.DB {
	return db.Preload("ScanResults", func(tx *gorm.DB) *gorm.DB {
		return tx.Order(clause.OrderByColumn{Column: clause.Column{Name: "rank"}})
	})
}

// visible lọc các scan user được xem:
//   - scan của chính user (upload từ app, hoặc ESP32 của user chụp)
//   - scan từ thiết bị được chia sẻ, chỉ tính từ lúc user tham gia
func visible(db *gorm.DB, userID uuid.UUID) *gorm.DB {
	return db.Where(`(scans.user_id = ? OR EXISTS (
		SELECT 1 FROM device_members dm
		WHERE dm.device_id = scans.device_id AND dm.user_id = ? AND dm.created_at <= scans.created_at))`,
		userID, userID)
}

func (r *Repository) FindVisible(id uint, userID uuid.UUID) (*Scan, error) {
	var s Scan
	if err := visible(preloadResults(r.db), userID).First(&s, id).Error; err != nil {
		return nil, err
	}
	return &s, nil
}

func (r *Repository) List(userID uuid.UUID, deviceID *uint, offset, limit int) ([]Scan, int64, error) {
	// tạo query mới mỗi lần dùng: gọi Count rồi dùng lại cùng 1 *gorm.DB cho Find sẽ bị dính điều kiện
	filter := func() *gorm.DB {
		tx := visible(r.db.Model(&Scan{}), userID)
		if deviceID != nil {
			tx = tx.Where("scans.device_id = ?", *deviceID)
		}
		return tx
	}
	var total int64
	if err := filter().Count(&total).Error; err != nil {
		return nil, 0, err
	}
	var scans []Scan
	err := preloadResults(filter()).Order("scans.created_at DESC").
		Offset(offset).Limit(limit).Find(&scans).Error
	return scans, total, err
}

func (r *Repository) Confirm(id, foodID uint) error {
	return r.db.Model(&Scan{}).Where("scan_id = ?", id).Updates(map[string]any{
		"confirmed_food_id": foodID,
		"confirmed_at":      time.Now(),
	}).Error
}
```

**`Server/internal/scan/service.go`**

```go
package scan

import (
	"bufio"
	"context"
	"errors"
	"io"
	"log"
	"net/http"
	"sort"

	"github.com/google/uuid"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/aiclient"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/storage"
)

const topK = 5 // số kết quả dự đoán giữ lại cho mỗi lần scan

var (
	ErrScanNotFound  = errors.New("scan not found")
	ErrInvalidImage  = errors.New("image must be jpeg or png")
	ErrImageTooLarge = errors.New("image too large")
	ErrAIUnavailable = errors.New("AI service unavailable")
)

type Service struct {
	repo    *Repository
	foods   *food.Reponsitory
	storage *storage.Local
	ai      *aiclient.Client
}

func NewService(repo *Repository, foods *food.Reponsitory, st *storage.Local, ai *aiclient.Client) *Service {
	return &Service{repo: repo, foods: foods, storage: st, ai: ai}
}

// detectImage đọc thử 512 byte đầu để biết đúng là ảnh jpeg/png (không tin đuôi file)
func detectImage(r io.Reader) (io.Reader, string, error) {
	br := bufio.NewReader(r)
	head, _ := br.Peek(512)
	switch http.DetectContentType(head) {
	case "image/jpeg":
		return br, ".jpg", nil
	case "image/png":
		return br, ".png", nil
	}
	return nil, "", ErrInvalidImage
}

func (s *Service) Create(ctx context.Context, in CreateInput) (*Response, error) {
	img, ext, err := detectImage(in.Image)
	if err != nil {
		return nil, err
	}
	url, path, err := s.storage.Save(img, ext)
	var tooLarge *http.MaxBytesError
	if errors.As(err, &tooLarge) {
		return nil, ErrImageTooLarge
	}
	if err != nil {
		return nil, err
	}

	preds, err := s.ai.Predict(ctx, path)
	if err != nil {
		log.Printf("scan: goi AI loi: %v", err)
		_ = s.storage.Remove(path)
		return nil, ErrAIUnavailable
	}
	sort.Slice(preds, func(i, j int) bool { return preds[i].Confidence > preds[j].Confidence })

	// AI trả về label -> đổi sang món ăn. Label chưa có trong bảng foods thì bỏ qua.
	labels := make([]string, len(preds))
	for i, p := range preds {
		labels[i] = p.Label
	}
	foods, err := s.foods.FindByLabels(labels)
	if err != nil {
		return nil, err
	}
	byLabel := make(map[string]food.Food, len(foods))
	names := make(map[uint]string, len(foods))
	for _, f := range foods {
		byLabel[f.Label] = f
		names[f.FoodID] = f.Name
	}

	sc := &Scan{
		UserID:    in.UserID,
		DeviceID:  in.DeviceID,
		ImageURL:  url,
		Source:    in.Source,
		Latitude:  in.Latitude,
		Longitude: in.Longitude,
	}
	for _, p := range preds {
		f, ok := byLabel[p.Label]
		if !ok {
			continue
		}
		sc.ScanResults = append(sc.ScanResults, ScanResult{
			Rank:       uint(len(sc.ScanResults) + 1),
			FoodID:     f.FoodID,
			Confidence: p.Confidence,
		})
		if len(sc.ScanResults) == topK {
			break
		}
	}

	if err := s.repo.Create(sc); err != nil {
		_ = s.storage.Remove(path)
		return nil, err
	}
	res := toResponse(sc, names)
	return &res, nil
}

// foodNames lấy tên món cho mọi kết quả của các scan (1 query cho tất cả)
func (s *Service) foodNames(scans []Scan) (map[uint]string, error) {
	var ids []uint
	for _, sc := range scans {
		for _, r := range sc.ScanResults {
			ids = append(ids, r.FoodID)
		}
	}
	names := map[uint]string{}
	foods, err := s.foods.FindByIDs(ids)
	if err != nil {
		return nil, err
	}
	for _, f := range foods {
		names[f.FoodID] = f.Name
	}
	return names, nil
}

func toResponse(s *Scan, names map[uint]string) Response {
	results := make([]ResultItem, len(s.ScanResults))
	for i, r := range s.ScanResults {
		results[i] = ResultItem{
			Rank:       r.Rank,
			FoodID:     r.FoodID,
			FoodName:   names[r.FoodID],
			Confidence: r.Confidence,
		}
	}
	return Response{
		ScanID:          s.ScanID,
		UserID:          s.UserID,
		DeviceID:        s.DeviceID,
		ImageURL:        s.ImageURL,
		Source:          s.Source,
		Latitude:        s.Latitude,
		Longitude:       s.Longitude,
		ConfirmedFoodID: s.ConfirmedFoodID,
		ConfirmedAt:     s.ConfirmedAt,
		CreatedAt:       s.CreatedAt,
		Results:         results,
	}
}

// findVisible: scan user không có quyền xem coi như không tồn tại (404, không lộ id hợp lệ)
func (s *Service) findVisible(id uint, userID uuid.UUID) (*Scan, error) {
	sc, err := s.repo.FindVisible(id, userID)
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, ErrScanNotFound
	}
	return sc, err
}

func (s *Service) Get(id uint, userID uuid.UUID) (*Response, error) {
	sc, err := s.findVisible(id, userID)
	if err != nil {
		return nil, err
	}
	names, err := s.foodNames([]Scan{*sc})
	if err != nil {
		return nil, err
	}
	res := toResponse(sc, names)
	return &res, nil
}

func (s *Service) List(userID uuid.UUID, q ListQuery) (*ListResponse, error) {
	scans, total, err := s.repo.List(userID, q.DeviceID, (q.Page-1)*q.Size, q.Size)
	if err != nil {
		return nil, err
	}
	names, err := s.foodNames(scans)
	if err != nil {
		return nil, err
	}
	items := make([]Response, len(scans))
	for i := range scans {
		items[i] = toResponse(&scans[i], names)
	}
	return &ListResponse{Items: items, Total: total, Page: q.Page, Size: q.Size}, nil
}

// Confirm: user chọn món đúng (được chọn món khác nếu AI đoán sai).
// Scan từ thiết bị chia sẻ: thành viên nào xác nhận cũng được, ai xác nhận sau thì ghi đè.
func (s *Service) Confirm(id uint, userID uuid.UUID, req *ConfirmRequest) (*Response, error) {
	if _, err := s.findVisible(id, userID); err != nil {
		return nil, err
	}
	ok, err := s.foods.FoodExist(req.FoodID)
	if err != nil {
		return nil, err
	}
	if !ok {
		return nil, food.ErrFoodNotFound
	}
	if err := s.repo.Confirm(id, req.FoodID); err != nil {
		return nil, err
	}
	return s.Get(id, userID)
}
```

**`Server/internal/scan/handler.go`**

```go
package scan

import (
	"errors"
	"log"
	"net/http"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"

	"github.com/nguyenduythuankttk/PBL4/server/internal/device"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/httpx"
)

type Handler struct {
	svc *Service
}

func NewHandler(svc *Service) *Handler {
	return &Handler{svc: svc}
}

// requireUser đọc user id do RequireAuth (app) hoặc device.RequireKey (ESP32) gắn vào
func requireUser(c *gin.Context) (uuid.UUID, bool) {
	id, ok := c.Get(middleware.ContextUserID)
	userID, _ := id.(uuid.UUID)
	if !ok || userID == uuid.Nil {
		c.JSON(http.StatusUnauthorized, gin.H{"error": "unauthorized"})
		return uuid.Nil, false
	}
	return userID, true
}

func respondError(c *gin.Context, err error) {
	switch {
	case errors.Is(err, ErrScanNotFound), errors.Is(err, food.ErrFoodNotFound):
		c.JSON(http.StatusNotFound, gin.H{"error": err.Error()})
	case errors.Is(err, ErrInvalidImage):
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
	case errors.Is(err, ErrImageTooLarge):
		c.JSON(http.StatusRequestEntityTooLarge, gin.H{"error": err.Error()})
	case errors.Is(err, ErrAIUnavailable):
		c.JSON(http.StatusBadGateway, gin.H{"error": err.Error()})
	default:
		log.Printf("scan: %v", err)
		c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
	}
}

// POST /scans  (app upload ảnh, multipart/form-data)
func (h *Handler) Upload(c *gin.Context) {
	userID, ok := requireUser(c)
	if !ok {
		return
	}
	var form UploadForm
	if err := c.ShouldBind(&form); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	if form.Image.Size > MaxImageSize {
		respondError(c, ErrImageTooLarge)
		return
	}
	f, err := form.Image.Open()
	if err != nil {
		respondError(c, err)
		return
	}
	defer f.Close()

	res, err := h.svc.Create(c.Request.Context(), CreateInput{
		UserID:    userID,
		Source:    UPLOAD,
		Image:     f,
		Latitude:  form.Lat,
		Longitude: form.Lng,
	})
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusCreated, res)
}

// POST /devices/scans  (ESP32 gửi ảnh JPEG thô trong body, header X-Device-Key)
func (h *Handler) UploadFromDevice(c *gin.Context) {
	userID, ok := requireUser(c) // chủ thiết bị, do device.RequireKey gắn vào
	if !ok {
		return
	}
	var q DeviceQuery
	if err := c.ShouldBindQuery(&q); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	deviceID := device.CurrentDeviceID(c)
	body := http.MaxBytesReader(c.Writer, c.Request.Body, MaxImageSize)

	res, err := h.svc.Create(c.Request.Context(), CreateInput{
		UserID:    userID,
		DeviceID:  &deviceID,
		Source:    ESP32,
		Image:     body,
		Latitude:  q.Lat,
		Longitude: q.Lng,
	})
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusCreated, res)
}

// GET /scans?page=&size=&device_id=
func (h *Handler) List(c *gin.Context) {
	userID, ok := requireUser(c)
	if !ok {
		return
	}
	var q ListQuery
	if err := c.ShouldBindQuery(&q); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	res, err := h.svc.List(userID, q)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// GET /scans/:id
func (h *Handler) Get(c *gin.Context) {
	userID, ok := requireUser(c)
	if !ok {
		return
	}
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	res, err := h.svc.Get(id, userID)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// POST /scans/:id/confirm
func (h *Handler) Confirm(c *gin.Context) {
	userID, ok := requireUser(c)
	if !ok {
		return
	}
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	var req ConfirmRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	res, err := h.svc.Confirm(id, userID, &req)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}
```

**`Server/routes/app/scan.go`** (file mới)

```go
package app

import (
	"log"

	"github.com/gin-gonic/gin"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/device"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/scan"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/aiclient"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/storage"
)

func registerScan(rg *gin.RouterGroup, db *gorm.DB, cfg *config.Config) {
	st, err := storage.NewLocal(cfg.UploadDir)
	if err != nil {
		log.Fatalf("Khong tao duoc thu muc upload: %v", err)
	}
	ai := aiclient.New(cfg.AIURL)
	h := scan.NewHandler(scan.NewService(scan.NewRepository(db), food.NewRepository(db), st, ai))

	// app: đăng nhập bằng JWT
	scans := rg.Group("/scans", middleware.RequireAuth(cfg))
	{
		scans.POST("", h.Upload)
		scans.GET("", h.List)
		scans.GET("/:id", h.Get)
		scans.POST("/:id/confirm", h.Confirm)
	}

	// ESP32: xác thực bằng header X-Device-Key
	deviceSvc := device.NewService(device.NewRepository(db))
	rg.POST("/devices/scans", device.RequireKey(deviceSvc), h.UploadFromDevice)
}
```

## 7. Những chỗ dễ sai

- **Ngoặc trong `visible()`.** GORM nối các `Where` bằng `AND`. Nếu điều kiện `A OR B` không có ngoặc, `First(&s, id)` sẽ thành `A OR B AND scan_id = ?`. Vì `AND` được tính trước `OR`, câu này trả nhầm scan khác của chính user. GORM chỉ tự thêm ngoặc khi tìm thấy chuỗi `" OR "` có dấu cách ở hai bên (xuống dòng hay tab là không nhận ra), nên tự bọc `( ... )` cho chắc.
- **Không dùng lại một `*gorm.DB` sau khi gọi `Count`.** `List` tạo query mới bằng hàm `filter()` cho mỗi lần (giống `filter` của module store).
- **Quét lại QR không lỗi.** `AddMember` dùng `clause.OnConflict{DoNothing: true}`; trên MySQL GORM sinh `ON DUPLICATE KEY UPDATE device_id = device_id`, nên giữ nguyên thời điểm tham gia cũ.
- **Thứ tự route.** `/devices/join`, `/devices/scans` (đường dẫn cố định) nằm cùng cấp với `/devices/:id`: gin từ 1.10 cho phép. Tên tham số phải thống nhất là `:id` ở mọi route, khác tên là gin panic.
- **`/devices/scans` đăng ký ngoài group `/devices`**, vì route này xác thực bằng `X-Device-Key` chứ không phải JWT.
- **So sánh thời gian.** GORM tạo cột `datetime(3)` cho MySQL, nên điều kiện "tham gia trước khi chụp" chính xác tới mili giây.
- **Mã chia sẻ có 16 byte ngẫu nhiên (128 bit)**, không đoán mò được. Nếu deploy thật thì vẫn nên thêm rate limit cho `/devices/join`.

## 8. Phía app và firmware

- **App của chủ:** gọi `POST /devices/:id/share`, vẽ `qr_content` thành QR bằng thư viện bất kỳ (vd Flutter `qr_flutter`, React Native `react-native-qrcode-svg`, web `qrcode`). Hiện đồng hồ đếm ngược theo `expires_at`; hết hạn thì gọi `share` lại. Nút "Ngừng chia sẻ" gọi `DELETE /devices/:id/share`.
- **App người quét:** mở camera quét QR (vd Flutter `mobile_scanner`). Kiểm tra nội dung bắt đầu bằng `pbl4://devices/join?code=`, rồi gửi `POST /devices/join` với `{"code": "<nội dung quét được>"}`. Server tự bỏ phần tiền tố.
- **Nhận scan mới:** hiện tại app hỏi lại (poll) `GET /scans?device_id=<id>&size=1` vài giây một lần. Muốn đẩy ngay lập tức thì thêm SSE hoặc WebSocket sau (mục 10).
- **ESP32:** không thay đổi, vẫn `POST /devices/scans` với header `X-Device-Key` và body là JPEG.

## 9. Test nhanh bằng curl

```bash
B=http://localhost:8080/api/v1
# 1. A và B đăng ký (lấy access_token trong response)
curl -s -X POST $B/auth/register -H 'Content-Type: application/json' \
  -d '{"username":"chu","email":"a@t.vn","password":"123456"}'
curl -s -X POST $B/auth/register -H 'Content-Type: application/json' \
  -d '{"username":"ban","email":"b@t.vn","password":"123456"}'
TA=<token của A>; TB=<token của B>

# 2. A tạo thiết bị → nhớ device_id và device_key
curl -s -X POST $B/devices -H "Authorization: Bearer $TA" -H 'Content-Type: application/json' -d '{"name":"Cam bàn 1"}'

# 3. A tạo QR
curl -s -X POST $B/devices/1/share -H "Authorization: Bearer $TA"

# 4. B "quét QR"
curl -s -X POST $B/devices/join -H "Authorization: Bearer $TB" -H 'Content-Type: application/json' \
  -d '{"code":"pbl4://devices/join?code=<code>"}'

# 5. ESP32 gửi ảnh
curl -s -X POST "$B/devices/scans?lat=16.05&lng=108.2" -H "X-Device-Key: <device_key>" \
  -H 'Content-Type: image/jpeg' --data-binary @pho.jpg

# 6. B xem được scan vừa chụp
curl -s "$B/scans?device_id=1" -H "Authorization: Bearer $TB"
```

Các ca đã test (55 ca, đều pass): tạo thiết bị, người ngoài xem/tạo QR (404), ESP32 sai key/thiếu key (401), body không phải ảnh (400), ảnh trên 5 MB (413), quét QR bằng nguyên nội dung hoặc chỉ code, quét lại (không lỗi), nhiều người quét cùng QR, chủ quét QR của mình (vẫn là owner), mã sai, mã đã huỷ, mã hết hạn (400), thành viên tạo QR/xoá thiết bị/xoá người khác (403), chủ tự rời (400), thành viên **không** xem được scan chụp trước khi tham gia, thành viên không xem được scan upload riêng của người khác, confirm scan chung, tự rời/bị xoá thì mất quyền xem, xoá thiết bị thì key cũ hết hiệu lực (401) và chủ vẫn giữ lịch sử.

## 10. Mở rộng (chưa làm)

- **Đổi device key** (`POST /devices/:id/rotate-key`) khi lỡ lộ key mà không muốn xoá thiết bị.
- **QR dán cố định trên thiết bị:** tiện hơn, nhưng ai chụp được QR là vào được. Nếu làm thì nên để chủ duyệt yêu cầu tham gia (thêm cột `status` pending/approved vào `device_members`).
- **Realtime:** endpoint SSE `GET /devices/:id/events` đẩy scan mới cho các thành viên, thay cho việc poll.
- **Giới hạn số thành viên** mỗi thiết bị (đếm `device_members` trước khi `AddMember`).

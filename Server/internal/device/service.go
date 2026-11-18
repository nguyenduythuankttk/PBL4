package device

import (
	"crypto/rand"
	"crypto/sha256"
	"encoding/hex"
	"errors"
	"math"
	"net"
	"strings"
	"time"
	"unicode/utf8"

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
	ErrInvalidDetails   = errors.New("device name must contain 1 to 100 characters")
	ErrInvalidLocation  = errors.New("provide both latitude (-90 to 90) and longitude (-180 to 180)")
	ErrInvalidLanIP     = errors.New("invalid lan ip")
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
		Latitude:   d.Latitude,
		Longitude:  d.Longitude,
		OwnerID:    d.OwnerID,
		Role:       role,
		LastSeenAt: d.LastSeenAt,
		LanIP:      d.LanIP,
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
	name := strings.TrimSpace(req.Name)
	if err := validateDetails(name, req.Latitude, req.Longitude); err != nil {
		return nil, err
	}
	key, err := randomHex(24)
	if err != nil {
		return nil, err
	}
	d := &Device{OwnerID: ownerID, Name: name, KeyHash: hashKey(key), Latitude: req.Latitude, Longitude: req.Longitude}
	if err := s.repo.Create(d); err != nil {
		return nil, err
	}
	return &CreatedResponse{Response: toResponse(d, ownerID), DeviceKey: key}, nil
}

func validateDetails(name string, lat, lng *float64) error {
	if name == "" || utf8.RuneCountInString(name) > 100 {
		return ErrInvalidDetails
	}
	if (lat == nil) != (lng == nil) {
		return ErrInvalidLocation
	}
	if lat != nil && (math.IsNaN(*lat) || math.IsNaN(*lng) || math.IsInf(*lat, 0) || math.IsInf(*lng, 0) || math.Abs(*lat) > 90 || math.Abs(*lng) > 180) {
		return ErrInvalidLocation
	}
	return nil
}

func adminResponse(d *Device, userID uuid.UUID) Response {
	res := toResponse(d, userID)
	if d.OwnerID != userID {
		res.Role = RoleAdmin
	}
	return res
}

func (s *Service) ListAll(userID uuid.UUID, q *ListQuery) (*ListResponse, error) {
	devices, total, err := s.repo.ListAll(q.Q, (q.Page-1)*q.Size, q.Size)
	if err != nil {
		return nil, err
	}
	items := make([]Response, len(devices))
	for i := range devices {
		items[i] = adminResponse(&devices[i], userID)
	}
	return &ListResponse{Items: items, Total: total, Page: q.Page, Size: q.Size}, nil
}

// UpdateByAdmin không thay đổi chủ sở hữu hay quyền chia sẻ thiết bị.
// GetByAdmin: admin xem mọi thiết bị, không cần là chủ / thành viên (màn kiosk lớn trên web, N7)
func (s *Service) GetByAdmin(id uint, adminID uuid.UUID) (*Response, error) {
	d, err := s.repo.FindByID(id)
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, ErrDeviceNotFound
	}
	if err != nil {
		return nil, err
	}
	res := adminResponse(d, adminID)
	return &res, nil
}

func (s *Service) UpdateByAdmin(id uint, userID uuid.UUID, req *UpdateRequest) (*Response, error) {
	d, err := s.repo.FindByID(id)
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, ErrDeviceNotFound
	}
	if err != nil {
		return nil, err
	}
	if req.Name != nil {
		d.Name = strings.TrimSpace(*req.Name)
	}
	if req.Latitude != nil {
		d.Latitude = req.Latitude
	}
	if req.Longitude != nil {
		d.Longitude = req.Longitude
	}
	if err := validateDetails(d.Name, d.Latitude, d.Longitude); err != nil {
		return nil, err
	}
	if err := s.repo.UpdateDetails(d); err != nil {
		return nil, err
	}
	res := adminResponse(d, userID)
	return &res, nil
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

// RotateKey (chủ thiết bị) tạo device key mới, key cũ hết hiệu lực ngay. Dùng khi key bị lộ
// (vd lỡ commit lên GitHub). Thành viên, lịch sử scan và vị trí giữ nguyên, chỉ phải nạp key mới vào firmware.
func (s *Service) RotateKey(id uint, userID uuid.UUID) (*CreatedResponse, error) {
	d, err := s.owned(id, userID)
	if err != nil {
		return nil, err
	}
	return s.rotate(d, toResponse(d, userID))
}

// RotateKeyByAdmin: admin tạo lại key cho thiết bị bất kỳ (giống AdminCreate, admin nhận key để nạp firmware).
func (s *Service) RotateKeyByAdmin(id uint, adminID uuid.UUID) (*CreatedResponse, error) {
	d, err := s.repo.FindByID(id)
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, ErrDeviceNotFound
	}
	if err != nil {
		return nil, err
	}
	return s.rotate(d, adminResponse(d, adminID))
}

func (s *Service) rotate(d *Device, res Response) (*CreatedResponse, error) {
	key, err := randomHex(24)
	if err != nil {
		return nil, err
	}
	if err := s.repo.SetKey(d.DeviceID, hashKey(key)); err != nil {
		return nil, err
	}
	res.LanIP = nil // SetKey đã xoá lan_ip
	return &CreatedResponse{Response: res, DeviceKey: key}, nil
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

// Heartbeat lưu IPv4 nội bộ ESP32 báo lên (10.x, 172.16-31.x, 192.168.x). App chỉ mở URL dựng từ IP này,
// nên không nhận IP công cộng, IPv6 hay chuỗi có cổng/đường dẫn.
func (s *Service) Heartbeat(deviceID uint, ip string) error {
	parsed := net.ParseIP(strings.TrimSpace(ip))
	if parsed == nil || parsed.To4() == nil || !parsed.IsPrivate() {
		return ErrInvalidLanIP
	}
	return s.repo.SetLanIP(deviceID, parsed.To4().String())
}

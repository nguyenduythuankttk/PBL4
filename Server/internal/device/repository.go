package device

import "gorm.io/gorm"
type Repository struct{
	db *gorm.DB
}
func NewRepository (db *gorm.DB) *Repository{
	return &Repository{db: db}	
}
func (r *Repository) Create(d Device) error{
	return r.db.Create(&d).Error
}
func (r *Repository) Update (d Device) error{
	return r.db.Save(&d).Error
}
func (r *Repository) Delete (deviceID uint) error{
	res := r.db.Delete(&Device{}, deviceID)
	if (res.Error != nil) {
		return res.Error
	}
	if (res.RowsAffected ==0 ){
		return gorm.ErrRecordNotFound
	}
	return nil
}
func (r *Repository) find(deviceID uint) (*Device, error){
	var d Device
	if err := r.db.Where("device_id = ?", deviceID).First(&d).Error; err != nil{
		return nil, err
	}
	return &d,nil
}
func (r *Repository) FindByID (deviceID uint) (*Device, error){
	return r.find(deviceID);
}

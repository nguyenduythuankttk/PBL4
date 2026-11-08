package main

// photo: ảnh trên Wikimedia Commons; giữ trang file, tác giả, giấy phép để ghi nguồn
type photo struct{ URL, Page, Author, License string }

// photos: label món -> ảnh Commons đã kiểm tra đúng món và tải được, ảnh đầu làm ảnh bìa.
// Tác giả + giấy phép (CC BY/BY-SA cần ghi nguồn khi dùng lại) lấy từ trang file trên Commons.
var photos = map[string][]photo{
	"pho": {
		{"https://upload.wikimedia.org/wikipedia/commons/5/53/Pho-Beef-Noodles-2008.jpg", "https://commons.wikimedia.org/wiki/File:Pho-Beef-Noodles-2008.jpg", "Kham Tran - www.khamtran.com", "CC BY 3.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/9/99/Ph%E1%BB%9F_b%C3%B2%2C_C%E1%BA%A7u_Gi%E1%BA%A5y%2C_H%C3%A0_N%E1%BB%99i.jpg/960px-Ph%E1%BB%9F_b%C3%B2%2C_C%E1%BA%A7u_Gi%E1%BA%A5y%2C_H%C3%A0_N%E1%BB%99i.jpg", "https://commons.wikimedia.org/wiki/File:Ph%E1%BB%9F_b%C3%B2,_C%E1%BA%A7u_Gi%E1%BA%A5y,_H%C3%A0_N%E1%BB%99i.jpg", "Codename5281", "CC BY-SA 3.0"},
	},
	"bun_bo_hue": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/b/bf/B%C3%BAn_b%C3%B2_hu%C3%AA_-_Dakao_Hoang.jpg/960px-B%C3%BAn_b%C3%B2_hu%C3%AA_-_Dakao_Hoang.jpg", "https://commons.wikimedia.org/wiki/File:B%C3%BAn_b%C3%B2_hu%C3%AA_-_Dakao_Hoang.jpg", "Alpha from Melbourne, Australia", "CC BY-SA 2.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/e/ee/B%C3%BAn_b%C3%B2_Hu%E1%BA%BF_minh28397.jpg/960px-B%C3%BAn_b%C3%B2_Hu%E1%BA%BF_minh28397.jpg", "https://commons.wikimedia.org/wiki/File:B%C3%BAn_b%C3%B2_Hu%E1%BA%BF_minh28397.jpg", "Minh28397", "CC BY-SA 4.0"},
	},
	"bun_rieu": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/0/0b/Bun_Rieu_-_Dakao_Hoang.jpg/960px-Bun_Rieu_-_Dakao_Hoang.jpg", "https://commons.wikimedia.org/wiki/File:Bun_Rieu_-_Dakao_Hoang.jpg", "Alpha from Melbourne, Australia", "CC BY-SA 2.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/9/98/Bun_rieu_with_herbs.jpg/960px-Bun_rieu_with_herbs.jpg", "https://commons.wikimedia.org/wiki/File:Bun_rieu_with_herbs.jpg", "Enoki Mushroom", "CC BY-SA 4.0"},
	},
	"bun_mam": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/a/a0/B%C3%BAn_m%E1%BA%AFm_B%E1%BA%A1c_Li%C3%AAu_t%E1%BA%A1i_%C4%91%C6%B0%E1%BB%9Dng_Nguy%E1%BB%85n_S%C6%A1n_th%C3%A1ng_7_n%C4%83m_2016_%282%29.jpg/960px-B%C3%BAn_m%E1%BA%AFm_B%E1%BA%A1c_Li%C3%AAu_t%E1%BA%A1i_%C4%91%C6%B0%E1%BB%9Dng_Nguy%E1%BB%85n_S%C6%A1n_th%C3%A1ng_7_n%C4%83m_2016_%282%29.jpg", "https://commons.wikimedia.org/wiki/File:B%C3%BAn_m%E1%BA%AFm_B%E1%BA%A1c_Li%C3%AAu_t%E1%BA%A1i_%C4%91%C6%B0%E1%BB%9Dng_Nguy%E1%BB%85n_S%C6%A1n_th%C3%A1ng_7_n%C4%83m_2016_(2).jpg", "Phương Huy", "Public domain"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/7/79/B%C3%BAn_M%E1%BA%AFm_S%C3%B3c_Tr%C4%83ng.jpg/960px-B%C3%BAn_M%E1%BA%AFm_S%C3%B3c_Tr%C4%83ng.jpg", "https://commons.wikimedia.org/wiki/File:B%C3%BAn_M%E1%BA%AFm_S%C3%B3c_Tr%C4%83ng.jpg", "Alpha", "CC BY-SA 2.0"},
	},
	"bun_thit_nuong": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/3/3b/Vietnamese_grilled_pork_with_rice_noodles_and_fish_sauce.jpg/960px-Vietnamese_grilled_pork_with_rice_noodles_and_fish_sauce.jpg", "https://commons.wikimedia.org/wiki/File:Vietnamese_grilled_pork_with_rice_noodles_and_fish_sauce.jpg", "HungryHuy", "CC BY 2.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/e/e5/Saigon_Bun_thit_nuong.jpg/960px-Saigon_Bun_thit_nuong.jpg", "https://commons.wikimedia.org/wiki/File:Saigon_Bun_thit_nuong.jpg", "Takeaway", "CC BY-SA 3.0"},
	},
	"bun_dau_mam_tom": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/f/fa/Fried_tofu%2C_rice_noodle_with_shrimp_paste.jpg/960px-Fried_tofu%2C_rice_noodle_with_shrimp_paste.jpg", "https://commons.wikimedia.org/wiki/File:Fried_tofu,_rice_noodle_with_shrimp_paste.jpg", "Khanh Ha, Tran", "CC BY-SA 4.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/b/b3/B%C3%BAn_%C4%91%E1%BA%ADu_3_ch%E1%BB%8B_em%2C_th%C3%A1ng_9_n%C4%83m_2018_%281%29.jpg/960px-B%C3%BAn_%C4%91%E1%BA%ADu_3_ch%E1%BB%8B_em%2C_th%C3%A1ng_9_n%C4%83m_2018_%281%29.jpg", "https://commons.wikimedia.org/wiki/File:B%C3%BAn_%C4%91%E1%BA%ADu_3_ch%E1%BB%8B_em,_th%C3%A1ng_9_n%C4%83m_2018_(1).jpg", "Phương Huy", "Public domain"},
	},
	"hu_tieu": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/0/04/H%E1%BB%A7_ti%E1%BA%BFu_Nam_Vang.jpg/960px-H%E1%BB%A7_ti%E1%BA%BFu_Nam_Vang.jpg", "https://commons.wikimedia.org/wiki/File:H%E1%BB%A7_ti%E1%BA%BFu_Nam_Vang.jpg", "SauceSupreme", "CC BY 2.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/9/97/H%E1%BB%A7_ti%E1%BA%BFu_Nam_Vang_S%C3%A0i_G%C3%B2n.jpg/960px-H%E1%BB%A7_ti%E1%BA%BFu_Nam_Vang_S%C3%A0i_G%C3%B2n.jpg", "https://commons.wikimedia.org/wiki/File:H%E1%BB%A7_ti%E1%BA%BFu_Nam_Vang_S%C3%A0i_G%C3%B2n.jpg", "Tonbi ko", "CC BY-SA 4.0"},
	},
	"mi_quang": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/d/df/Mi_Quang_1A_Danang.jpg/960px-Mi_Quang_1A_Danang.jpg", "https://commons.wikimedia.org/wiki/File:Mi_Quang_1A_Danang.jpg", "Jpatokal", "CC BY-SA 4.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/5/57/M%C3%AC_Qu%E1%BA%A3ng%2C_Da_Nang%2C_Vietnam.jpg/960px-M%C3%AC_Qu%E1%BA%A3ng%2C_Da_Nang%2C_Vietnam.jpg", "https://commons.wikimedia.org/wiki/File:M%C3%AC_Qu%E1%BA%A3ng,_Da_Nang,_Vietnam.jpg", "Christopher Crouzet", "CC BY-SA 4.0"},
	},
	"cao_lau": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/5/51/Cao_Lau_-_Ba_Be%2C_Hoi_An_Market_VND15000.jpg/960px-Cao_Lau_-_Ba_Be%2C_Hoi_An_Market_VND15000.jpg", "https://commons.wikimedia.org/wiki/File:Cao_Lau_-_Ba_Be,_Hoi_An_Market_VND15000.jpg", "avlxyz", "CC BY-SA 2.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/9/9e/Cao_l%E1%BA%A7u_in_Hoi_An.jpg/960px-Cao_l%E1%BA%A7u_in_Hoi_An.jpg", "https://commons.wikimedia.org/wiki/File:Cao_l%E1%BA%A7u_in_Hoi_An.jpg", "Christophe95", "CC BY-SA 4.0"},
	},
	"banh_canh": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/8/88/B%C3%A1nh_canh_t%E1%BA%A1i_Ng%C3%A3_B%E1%BA%A3y.JPG/960px-B%C3%A1nh_canh_t%E1%BA%A1i_Ng%C3%A3_B%E1%BA%A3y.JPG", "https://commons.wikimedia.org/wiki/File:B%C3%A1nh_canh_t%E1%BA%A1i_Ng%C3%A3_B%E1%BA%A3y.JPG", "Tonbi ko", "CC BY-SA 4.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/0/0c/B%C3%A1nh_canh.jpg/960px-B%C3%A1nh_canh.jpg", "https://commons.wikimedia.org/wiki/File:B%C3%A1nh_canh.jpg", "SauceSupreme", "CC BY 2.0"},
	},
	"banh_mi": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/6/6c/B%C3%A1nh_m%C3%AC_th%E1%BB%8Bt_ngu%E1%BB%99i.jpg/960px-B%C3%A1nh_m%C3%AC_th%E1%BB%8Bt_ngu%E1%BB%99i.jpg", "https://commons.wikimedia.org/wiki/File:B%C3%A1nh_m%C3%AC_th%E1%BB%8Bt_ngu%E1%BB%99i.jpg", "Minh Nguyen", "CC BY-SA 4.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/2/2a/Special_Banh_Mi_%289986053144%29.jpg/960px-Special_Banh_Mi_%289986053144%29.jpg", "https://commons.wikimedia.org/wiki/File:Special_Banh_Mi_(9986053144).jpg", "Paul Sableman from St. Louis, MO", "CC BY 2.0"},
	},
	"banh_xeo": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/0/05/Banh_Xeo%2C_Eden_Center.jpg/960px-Banh_Xeo%2C_Eden_Center.jpg", "https://commons.wikimedia.org/wiki/File:Banh_Xeo,_Eden_Center.jpg", "freshcrackedpepper (Flickr)", "CC BY 2.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/e/e6/B%C3%A1nh_x%C3%A8o_with_pork_sausage_and_shrimp_served_with_various_garnishes.jpg/960px-B%C3%A1nh_x%C3%A8o_with_pork_sausage_and_shrimp_served_with_various_garnishes.jpg", "https://commons.wikimedia.org/wiki/File:B%C3%A1nh_x%C3%A8o_with_pork_sausage_and_shrimp_served_with_various_garnishes.jpg", "Ser Amantio di Nicolao", "CC BY-SA 4.0"},
	},
	"banh_khot": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/3/3a/Brodard_-_Banh_khot.jpg/960px-Brodard_-_Banh_khot.jpg", "https://commons.wikimedia.org/wiki/File:Brodard_-_Banh_khot.jpg", "manda_wong", "CC BY 2.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/b/ba/B%C3%A1nh_kh%E1%BB%8Dt_tr%C3%AAn_khu%C3%B4n.jpg/960px-B%C3%A1nh_kh%E1%BB%8Dt_tr%C3%AAn_khu%C3%B4n.jpg", "https://commons.wikimedia.org/wiki/File:B%C3%A1nh_kh%E1%BB%8Dt_tr%C3%AAn_khu%C3%B4n.jpg", "Joshua Rappeneker from Tokyo, Japan", "CC BY-SA 2.0"},
	},
	"banh_can": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/8/88/B%C3%A1nh_c%C4%83n_in_phan_rang%2C_vietnam.jpg/960px-B%C3%A1nh_c%C4%83n_in_phan_rang%2C_vietnam.jpg", "https://commons.wikimedia.org/wiki/File:B%C3%A1nh_c%C4%83n_in_phan_rang,_vietnam.jpg", "Saigon Time", "CC0"},
	},
	"banh_cuon": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/9/97/B%C3%A1nh_cu%E1%BB%91n_nh%C3%A2n_th%E1%BB%8Bt.JPG/960px-B%C3%A1nh_cu%E1%BB%91n_nh%C3%A2n_th%E1%BB%8Bt.JPG", "https://commons.wikimedia.org/wiki/File:B%C3%A1nh_cu%E1%BB%91n_nh%C3%A2n_th%E1%BB%8Bt.JPG", "Casablanca1911 at vi.wikipedia", "Public domain"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/0/03/Banh_cuon_nhan_thit_cha_lua%2C_Banh_Cuon_Thang_Long.jpg/960px-Banh_cuon_nhan_thit_cha_lua%2C_Banh_Cuon_Thang_Long.jpg", "https://commons.wikimedia.org/wiki/File:Banh_cuon_nhan_thit_cha_lua,_Banh_Cuon_Thang_Long.jpg", "Ser Amantio di Nicolao", "CC BY-SA 4.0"},
	},
	"banh_beo": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/4/41/B%C3%A1nh_B%C3%A8o%2C_Da_Nang%2C_Vietnam.jpg/960px-B%C3%A1nh_B%C3%A8o%2C_Da_Nang%2C_Vietnam.jpg", "https://commons.wikimedia.org/wiki/File:B%C3%A1nh_B%C3%A8o,_Da_Nang,_Vietnam.jpg", "Christopher Crouzet", "CC BY-SA 4.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/c/c4/B%C3%A1nh_b%C3%A8o_at_Nha_Trang%2C_Eden_Center%2C_January_2025.jpg/960px-B%C3%A1nh_b%C3%A8o_at_Nha_Trang%2C_Eden_Center%2C_January_2025.jpg", "https://commons.wikimedia.org/wiki/File:B%C3%A1nh_b%C3%A8o_at_Nha_Trang,_Eden_Center,_January_2025.jpg", "Ser Amantio di Nicolao", "CC0"},
	},
	"banh_bot_loc": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/f/ff/Transluent_ravioli_in_Hanoi.jpg/960px-Transluent_ravioli_in_Hanoi.jpg", "https://commons.wikimedia.org/wiki/File:Transluent_ravioli_in_Hanoi.jpg", "Amenoc", "CC0"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/c/c1/Banh_bot_loc.JPG/960px-Banh_bot_loc.JPG", "https://commons.wikimedia.org/wiki/File:Banh_bot_loc.JPG", "Viethavvh at Vietnamese Wikipedia", "Public domain"},
	},
	"banh_duc": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/0/00/Banhduc-northern.jpg/960px-Banhduc-northern.jpg", "https://commons.wikimedia.org/wiki/File:Banhduc-northern.jpg", "Flickr user hongnhung106", "CC BY 2.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/1/17/Banhduc.jpg/960px-Banhduc.jpg", "https://commons.wikimedia.org/wiki/File:Banhduc.jpg", "Nha Le Hoan from Ho Chi Minh, Viet Nam", "CC BY 2.0"},
	},
	"banh_gio": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/9/91/B%C3%A1nh_gi%C3%B2.jpg/960px-B%C3%A1nh_gi%C3%B2.jpg", "https://commons.wikimedia.org/wiki/File:B%C3%A1nh_gi%C3%B2.jpg", "Thang Nguyen from Nottingham, United Kingdom", "CC BY-SA 2.0"},
	},
	"banh_chung": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/4/4b/Banh_chung%2C_Tet_VinaKUL_2013.jpg/960px-Banh_chung%2C_Tet_VinaKUL_2013.jpg", "https://commons.wikimedia.org/wiki/File:Banh_chung,_Tet_VinaKUL_2013.jpg", "Atox03", "CC BY-SA 4.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/a/ad/Banh_chung_vuong_2.JPG/960px-Banh_chung_vuong_2.JPG", "https://commons.wikimedia.org/wiki/File:Banh_chung_vuong_2.JPG", "Viethavvh at vi.wikipedia", "Public domain"},
	},
	"banh_tet": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/1/1e/Banh_tet.jpg/960px-Banh_tet.jpg", "https://commons.wikimedia.org/wiki/File:Banh_tet.jpg", "viviandnguyen_", "CC BY-SA 2.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/2/2b/Banh_Tet.jpg/960px-Banh_Tet.jpg", "https://commons.wikimedia.org/wiki/File:Banh_Tet.jpg", "Ron Diggity", "CC BY 2.0"},
	},
	"banh_trang_nuong": {
		{"https://upload.wikimedia.org/wikipedia/commons/d/d8/Pizzabanhtrangnuong1.jpg", "https://commons.wikimedia.org/wiki/File:Pizzabanhtrangnuong1.jpg", "Huutai11791", "CC BY-SA 3.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/a/a9/Pizzabanhtrangnuong3.JPG", "https://commons.wikimedia.org/wiki/File:Pizzabanhtrangnuong3.JPG", "Huutai11791", "CC BY-SA 3.0"},
	},
	"banh_pia": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/9/9a/B%C3%A1nh_p%C3%ADa_new.jpg/960px-B%C3%A1nh_p%C3%ADa_new.jpg", "https://commons.wikimedia.org/wiki/File:B%C3%A1nh_p%C3%ADa_new.jpg", "TonySam123", "CC BY-SA 3.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/4/4c/B%C3%A1nh_p%C3%ADa.JPG/960px-B%C3%A1nh_p%C3%ADa.JPG", "https://commons.wikimedia.org/wiki/File:B%C3%A1nh_p%C3%ADa.JPG", "Nguyễn Thanh Quang", "CC BY-SA 3.0"},
	},
	"com_tam": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/8/8e/Com-Tam-2008.jpg/960px-Com-Tam-2008.jpg", "https://commons.wikimedia.org/wiki/File:Com-Tam-2008.jpg", "Kham Tran", "CC BY-SA 3.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/b/b0/C%C6%A1m_T%E1%BA%A5m%2C_Da_Nang%2C_Vietnam.jpg/960px-C%C6%A1m_T%E1%BA%A5m%2C_Da_Nang%2C_Vietnam.jpg", "https://commons.wikimedia.org/wiki/File:C%C6%A1m_T%E1%BA%A5m,_Da_Nang,_Vietnam.jpg", "Christopher Crouzet", "CC BY-SA 4.0"},
	},
	"xoi_xeo": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/f/f9/X%C3%B4i_x%C3%A9o.jpg/960px-X%C3%B4i_x%C3%A9o.jpg", "https://commons.wikimedia.org/wiki/File:X%C3%B4i_x%C3%A9o.jpg", "Viethavvh", "CC BY-SA 4.0"},
	},
	"chao_long": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/8/82/Ch%C3%A1o_l%C3%B2ng.jpg/960px-Ch%C3%A1o_l%C3%B2ng.jpg", "https://commons.wikimedia.org/wiki/File:Ch%C3%A1o_l%C3%B2ng.jpg", "hongnhung106", "CC BY 2.0"},
	},
	"canh_chua": {
		{"https://upload.wikimedia.org/wikipedia/commons/a/a0/Canhchua2.jpg", "https://commons.wikimedia.org/wiki/File:Canhchua2.jpg", "Jason Hutchens", "CC BY 2.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/4/43/Canh_chua_c%C3%A1_l%C3%B3c_%E1%BB%9F_Th%E1%BB%A7y_Tr%C3%BAc_Qu%C3%A1n%2C_%C4%91%C6%B0%E1%BB%9Dng_Nguy%E1%BB%85n_Nh%E1%BB%AF_L%C3%A3m_%283%29.jpg/960px-Canh_chua_c%C3%A1_l%C3%B3c_%E1%BB%9F_Th%E1%BB%A7y_Tr%C3%BAc_Qu%C3%A1n%2C_%C4%91%C6%B0%E1%BB%9Dng_Nguy%E1%BB%85n_Nh%E1%BB%AF_L%C3%A3m_%283%29.jpg", "https://commons.wikimedia.org/wiki/File:Canh_chua_c%C3%A1_l%C3%B3c_%E1%BB%9F_Th%E1%BB%A7y_Tr%C3%BAc_Qu%C3%A1n,_%C4%91%C6%B0%E1%BB%9Dng_Nguy%E1%BB%85n_Nh%E1%BB%AF_L%C3%A3m_(3).jpg", "Phương Huy", "Public domain"},
	},
	"ca_kho_to": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/7/7c/C%C3%A1_kho_t%E1%BB%99%2C_c%C3%A1_h%C3%BA.jpg/960px-C%C3%A1_kho_t%E1%BB%99%2C_c%C3%A1_h%C3%BA.jpg", "https://commons.wikimedia.org/wiki/File:C%C3%A1_kho_t%E1%BB%99,_c%C3%A1_h%C3%BA.jpg", "Charles Haynes", "CC BY-SA 2.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/e/e9/Ph%C3%BA_Qu%E1%BB%91c_2022_%28c%C3%A1_kho_t%E1%BB%99%29_%281%29.jpg/960px-Ph%C3%BA_Qu%E1%BB%91c_2022_%28c%C3%A1_kho_t%E1%BB%99%29_%281%29.jpg", "https://commons.wikimedia.org/wiki/File:Ph%C3%BA_Qu%E1%BB%91c_2022_(c%C3%A1_kho_t%E1%BB%99)_(1).jpg", "Phương Huy", "CC BY-SA 4.0"},
	},
	"goi_cuon": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/e/e9/Spring_rolls_with_peanut_sauce.jpg/960px-Spring_rolls_with_peanut_sauce.jpg", "https://commons.wikimedia.org/wiki/File:Spring_rolls_with_peanut_sauce.jpg", "T.Tseng", "CC BY 2.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/5/57/Vietnamese_spring_rolls_%2823691938909%29.jpg/960px-Vietnamese_spring_rolls_%2823691938909%29.jpg", "https://commons.wikimedia.org/wiki/File:Vietnamese_spring_rolls_(23691938909).jpg", "pelican from Tokyo, Japan", "CC BY-SA 2.0"},
	},
	"nem_chua": {
		{"https://upload.wikimedia.org/wikipedia/commons/thumb/c/cf/Nem_chua.jpg/960px-Nem_chua.jpg", "https://commons.wikimedia.org/wiki/File:Nem_chua.jpg", "Ron Diggity", "CC BY 2.0"},
		{"https://upload.wikimedia.org/wikipedia/commons/e/e5/Vietnamese_Nem_Chua_Pic.png", "https://commons.wikimedia.org/wiki/File:Vietnamese_Nem_Chua_Pic.png", "Raptors416", "CC BY-SA 4.0"},
	},
}

USE elwinsh_db;

-- =========================================================
-- 1. Branches
-- =========================================================
INSERT INTO branches (name_en, name_ar, address_en, address_ar, phone) VALUES
('Branch 1 - El Geish',    'الفرع الأول - شارع الجيش',    'El Geish St., next to Orange branch, Zefta',                                'زفتى - شارع الجيش، بجوار فرع أورانج',                 '01064808080'),
('Branch 2 - El Fondoq',   'الفرع الثاني - شارع الفندق',  'El Fondoq St., in front of WE branch, Zefta',                               'زفتى - شارع الفندق، أمام فرع وي',                     '01140640656'),
('Branch 3 - El Gomhoria', 'الفرع الثالث - شارع الجمهورية','El Gomhoria St., in front of the Old Educational Administration, Zefta',   'زفتى - شارع الجمهورية، أمام الإدارة التعليمية القديمة','01064808080');

-- =========================================================
-- 2. Global Store Settings (Editable from Owner Dashboard)
-- =========================================================
INSERT INTO store_settings (setting_key, setting_value, description) VALUES
('tax_rate',              '14.00', 'Sales tax percentage applied at POS checkout (set to 0 for tax-inclusive pricing)'),
('slow_moving_days',      '30',    'Number of days without a sale before an item is flagged as slow-moving'),
('default_reorder_level', '5',     'Default low-stock threshold for newly added branch inventory'),
('currency_code',         'EGP',   'Store display currency'),
('receipt_footer_en',     'Thank you for shopping at El Winsh! Keep this receipt for warranty service.', 'English footer message printed on receipts'),
('receipt_footer_ar',     'شكراً لتسوقكم من الونش! يرجى الاحتفاظ بالفاتورة لخدمات الضمان.',                'Arabic footer message printed on receipts');

-- =========================================================
-- 3. Categories
-- =========================================================
-- 1 = Smartphones | 2 = Accessories | 3 = Audio & Earbuds | 4 = Smart Watches | 5 = Tablets
INSERT INTO categories (name_en, name_ar) VALUES
('Smartphones',     'الهواتف الذكية'),
('Accessories',     'الإكسسوارات'),
('Audio & Earbuds', 'سماعات وصوتيات'),
('Smart Watches',   'ساعات ذكية'),
('Tablets',         'أجهزة لوحية');

-- =========================================================
-- 4. Starter Staff Accounts
-- All dev accounts use BCrypt hash for password: "password"
-- =========================================================
INSERT INTO users (username, password_hash, full_name, email, role, branch_id, active) VALUES
('owner',    '$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG', 'El Winsh Owner',      'owner@elwinsh.local',    'OWNER',      NULL, TRUE),
('manager1', '$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG', 'Branch 1 Manager',    'manager1@elwinsh.local', 'MANAGER',    1,    TRUE),
('manager2', '$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG', 'Branch 2 Manager',    'manager2@elwinsh.local', 'MANAGER',    2,    TRUE),
('cashier1', '$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG', 'Branch 1 Cashier',    'cashier1@elwinsh.local', 'CASHIER',    1,    TRUE),
('tech1',    '$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG', 'Branch 1 Technician', 'tech1@elwinsh.local',    'TECHNICIAN', 1,    TRUE);

-- =========================================================
-- 5. Products (IDs 1–29)
-- =========================================================
INSERT INTO products (sku, name_en, name_ar, brand, category_id, price, cost_price, warranty_months, specs_en, specs_ar, image_url, active) VALUES
-- 1
(
    'ELW-PHN-001',
    'Samsung Galaxy A55 5G (8GB / 256GB)',
    'سامسونج جالاكسي A55 5G (8 جيجا / 256 جيجا)',
    'Samsung', 1, 18500.00, 16200.00, 12,
    '6.6" Super AMOLED 120Hz | Exynos 1480 | 50MP OIS Camera | 5000mAh Battery',
    'شاشة 6.6 بوصة سوبر أموليد 120 هرتز | معالج إكسينوس 1480 | كاميرا 50 ميجابكسل | بطارية 5000 مللي أمبير',
    '/images/products/galaxy-a55.jpg', TRUE
),
-- 2
(
    'ELW-EAR-001',
    'Anker Soundcore R50i Wireless Earbuds',
    'سماعة أنكر ساوندكور R50i لاسلكية',
    'Anker', 3, 1150.00, 820.00, 6,
    'Bluetooth 5.3 | 10mm Drivers | 30H Total Playtime | IPX5 Water Resistant',
    'بلوتوث 5.3 | بطارية حتى 30 ساعة تشغيل | مقاومة للماء IPX5',
    '/images/products/soundcore-r50i.jpg', TRUE
),
-- 3
(
    'ELW-PHN-002',
    'Samsung Galaxy S25 Ultra (12GB / 512GB) - Titanium Black',
    'سامسونج جالاكسي S25 ألترا (12 جيجا / 512 جيجا) - أسود تيتانيوم',
    'Samsung', 1, 72999.00, 65500.00, 12,
    '6.9" QHD+ 120Hz (3120x1440) | 12GB RAM / 512GB Storage | 200MP Camera | S Pen | Galaxy AI',
    'شاشة 6.9 بوصة QHD+ 120 هرتز | رام 12 جيجا / تخزين 512 جيجا | كاميرا 200 ميجابكسل | قلم S Pen | ذكاء اصطناعي',
    '/images/products/galaxy-s25-ultra.jpg', TRUE
),
-- 4
(
    'ELW-PHN-003',
    'Samsung Galaxy S26+ (12GB / 256GB) - Cobalt Violet',
    'سامسونج جالاكسي S26 بلس (12 جيجا / 256 جيجا) - بنفسجي كوبالت',
    'Samsung', 1, 59999.00, 53800.00, 12,
    '6.7" QHD+ Built-in Privacy Display | 12GB RAM / 256GB Storage | 200MP Camera | 5000mAh Battery | One UI 8.5 | 5G',
    'شاشة 6.7 بوصة QHD+ بميزة الخصوصية | رام 12 جيجا / تخزين 256 جيجا | كاميرا 200 ميجابكسل | بطارية 5000 مللي أمبير | 5G',
    '/images/products/galaxy-s26-plus.jpg', TRUE
),
-- 5
(
    'ELW-PHN-004',
    'Samsung Galaxy A36 5G (8GB / 256GB) - Black',
    'سامسونج جالاكسي A36 5G (8 جيجا / 256 جيجا) - أسود',
    'Samsung', 1, 23500.00, 20800.00, 12,
    '6.7" FHD+ 120Hz (1080x2340) | 8GB RAM / 256GB Storage | Octa-Core 2.4GHz | 6x OS Upgrades | 5G',
    'شاشة 6.7 بوصة FHD+ 120 هرتز | رام 8 جيجا / تخزين 256 جيجا | معالج ثماني النواة | 6 تحديثات للنظام | 5G',
    '/images/products/galaxy-a36-5g.jpg', TRUE
),
-- 6
(
    'ELW-TAB-001',
    'Apple iPad (A16) 11-inch Wi-Fi (128GB) - Silver',
    'آبل آيباد شريحة A16 مقاس 11 بوصة واي فاي (128 جيجا) - فضي',
    'Apple', 5, 27444.44, 24500.00, 12,
    '11" Liquid Retina Display | Apple A16 Chip | 6GB RAM / 128GB Storage | Wi-Fi 6 | 12MP Front & Rear Cameras | Touch ID',
    'شاشة 11 بوصة ليكويد ريتينا | شريحة A16 | رام 6 جيجا / تخزين 128 جيجا | واي فاي 6 | كاميرا 12 ميجابكسل | بصمة Touch ID',
    '/images/products/ipad-a16-11.jpg', TRUE
),
-- 7
(
    'ELW-PHN-005',
    'Apple iPhone 17 (256GB) - Sage',
    'آبل آيفون 17 (256 جيجا) - أخضر سيج',
    'Apple', 1, 73727.41, 66500.00, 24,
    '6.3" Super Retina XDR 120Hz | A19 Chip | 256GB Storage | Dual 48MP Cameras | Face ID | Tax Paid | 2-Year Official Warranty',
    'شاشة 6.3 بوصة سوبر ريتينا 120 هرتز | شريحة A19 | تخزين 256 جيجا | كاميرا مزدوجة 48 ميجابكسل | بصمة الوجه | ضمان رسمي سنتين',
    '/images/products/iphone-17-sage.jpg', TRUE
),
-- 8
(
    'ELW-ACC-001',
    'Apple AirTag Item Locator (Pack of 1) - White',
    'آبل إير تاج لتتبع الأغراض (قطعة واحدة) - أبيض',
    'Apple', 2, 1656.00, 1250.00, 12,
    'Model MX532LL/A | Ultra Wideband, Bluetooth & NFC | Precision Finding via Find My App | Replaceable Battery Included',
    'موديل MX532LL/A | بلوتوث و NFC وتقنية Ultra Wideband | تتبع دقيق عبر تطبيق Find My | بطارية قابلة للاستبدال',
    '/images/products/apple-airtag.jpg', TRUE
),
-- 9
(
    'ELW-WTC-001',
    'Apple Watch Series 11 GPS 42mm - Silver / Purple Fog Band (M/L)',
    'ساعة آبل سيريس 11 GPS مقاس 42 مم - فضي مع سوار بنفسجي (M/L)',
    'Apple', 4, 23564.62, 20900.00, 12,
    '42mm Always-On Display | Silver Aluminium Case | GPS | Sleep Score & Health Monitoring | Water Resistant',
    'شاشة 42 مم دائمة التشغيل | هيكل ألومنيوم فضي | GPS | تتبع النوم والصحة واللياقة | مقاومة للماء',
    '/images/products/apple-watch-s11.jpg', TRUE
),
-- 10
(
    'ELW-EAR-002',
    'Apple AirPods 4 with Active Noise Cancellation',
    'سماعة آبل إيربودز 4 مع إلغاء الضوضاء النشط (ANC)',
    'Apple', 3, 9549.52, 8200.00, 12,
    'Apple H2 Chip | Active Noise Cancellation | Adaptive Audio & Transparency Mode | Spatial Audio | USB-C Wireless Charging Case',
    'شريحة آبل H2 | إلغاء الضوضاء النشط ANC | الصوت التكيفي ووضع الشفافية | الصوت المكاني | علبة شحن لاسلكي USB-C',
    '/images/products/airpods-4-anc.jpg', TRUE
),
-- 11
(
    'ELW-PHN-006',
    'Apple iPhone 18 Pro Max (1TB) - Burgundy',
    'آبل آيفون 18 برو ماكس (1 تيرابايت) - عنابي',
    'Apple', 1, 179500.00, 164000.00, 12,
    '6.9" Super Retina XDR ProMotion | 1TB Storage | 48MP Fusion Main Camera with Variable Aperture | 5G | Dual SIM | USB-C',
    'شاشة 6.9 بوصة سوبر ريتينا برو موشن | تخزين 1 تيرابايت | كاميرا 48 ميجابكسل بفتحة عدسة متغيرة | 5G | شريحتين | USB-C',
    '/images/products/iphone-18-pro-max.jpg', TRUE
),
-- 12
(
    'ELW-PHN-007',
    'Apple iPhone Air (256GB) - Cloud White',
    'آبل آيفون إير (256 جيجا) - أبيض سحابي',
    'Apple', 1, 83333.00, 75500.00, 24,
    '6.5" Display | 256GB Storage | Face ID | Unlocked 5G | Tax Paid | 2-Year Official Warranty',
    'شاشة 6.5 بوصة | تخزين 256 جيجا | بصمة الوجه Face ID | يدعم 5G | مدفوع الضريبة | ضمان رسمي سنتين',
    '/images/products/iphone-air-white.jpg', TRUE
),
-- 13
(
    'ELW-ACC-002',
    'iLodn MagSafe Magnetic Card Wallet - Midnight Black',
    'محفظة بطاقات مغناطيسية iLodn متوافقة مع MagSafe - أسود',
    'iLodn', 2, 125.21, 75.00, 0,
    'Compatible with iPhone 12-17 Series (MagSafe) | Faux Leather | Non-Cutout Slim Card Holder | 9.8 x 6.7 x 1.3 cm',
    'متوافقة مع آيفون 12 إلى 17 (MagSafe) | جلد صناعي فاخر | حافظة بطاقات مغناطيسية نحيفة',
    '/images/products/ilodn-magsafe-wallet.jpg', TRUE
),
-- 14
(
    'ELW-PHN-008',
    'Xiaomi Redmi Note 15 Pro 5G (12GB / 256GB) - Black',
    'شاومي ريدمي نوت 15 برو 5G (12 جيجا / 256 جيجا) - أسود',
    'Xiaomi', 1, 26000.00, 23200.00, 18,
    '6.83" 1.5K CrystalRes AMOLED 120Hz | 12GB RAM / 256GB Storage | 200MP Camera | 6580mAh Battery | IP66/IP68 | Gorilla Glass Victus 2 | 18-Month Local Warranty',
    'شاشة 6.83 بوصة AMOLED 120 هرتز | رام 12 جيجا / تخزين 256 جيجا | كاميرا 200 ميجابكسل | بطارية 6580 مللي أمبير | مقاومة للماء والغبار IP66/IP68 | ضمان محلي 18 شهراً',
    '/images/products/redmi-note-15-pro-5g.jpg', TRUE
),
-- 15
(
    'ELW-PHN-009',
    'Xiaomi Redmi A7 Pro 4G (4GB / 128GB) - Mist Blue',
    'شاومي ريدمي A7 برو 4G (4 جيجا / 128 جيجا) - أزرق فاتح',
    'Xiaomi', 1, 8990.00, 7800.00, 18,
    '6.9" 120Hz Display | 4GB RAM / 128GB Storage | Octa-Core Processor | 13MP AI Dual Camera | 6000mAh Battery | Xiaomi HyperOS | 18-Month Warranty',
    'شاشة 6.9 بوصة 120 هرتز | رام 4 جيجا / تخزين 128 جيجا | معالج ثماني النواة | كاميرا مزدوجة 13 ميجابكسل | بطارية 6000 مللي أمبير | نظام HyperOS | ضمان 18 شهراً',
    '/images/products/redmi-a7-pro.jpg', TRUE
),
-- 16
(
    'ELW-PHN-010',
    'HONOR X9d 5G (8GB / 256GB) - Reddish Brown',
    'هونر X9d 5G (8 جيجا / 256 جيجا) - بني محمر',
    'HONOR', 1, 20499.00, 18200.00, 12,
    '6.79" 1.5K 120Hz AMOLED | Snapdragon 6 Gen 4 | 8GB RAM / 256GB Storage | 66W HONOR SuperCharge | 5G | Tax Paid',
    'شاشة 6.79 بوصة AMOLED 120 هرتز | معالج سناب دراجون 6 الجيل 4 | رام 8 جيجا / تخزين 256 جيجا | شحن سريع 66 واط | 5G | مدفوع الضريبة',
    '/images/products/honor-x9d-5g.jpg', TRUE
),
-- 17
(
    'ELW-PHN-011',
    'HONOR 600 Pro 5G (12GB / 512GB) - Orange + Watch FIT Bundle',
    'هونر 600 برو 5G (12 جيجا / 512 جيجا) - برتقالي مع ساعة Watch FIT',
    'HONOR', 1, 53531.21, 48000.00, 12,
    '6.57" AMOLED 120Hz (2728x1264) | Snapdragon 8 Elite | 12GB RAM / 512GB Storage | 200MP+50MP+12MP OIS Camera | 80W SuperCharge | Includes Watch FIT',
    'شاشة 6.57 بوصة AMOLED 120 هرتز | معالج سناب دراجون 8 إيليت | رام 12 جيجا / تخزين 512 جيجا | كاميرا ثلاثية 200+50+12 ميجابكسل | شحن 80 واط | يشمل ساعة Watch FIT',
    '/images/products/honor-600-pro-5g.jpg', TRUE
),
-- 18
(
    'ELW-PHN-012',
    'HONOR Magic 8 Pro 5G (12GB / 512GB) - Black + Magic Fit Active Bundle',
    'هونر ماجيك 8 برو 5G (12 جيجا / 512 جيجا) - أسود مع ساعة Magic Fit Active',
    'HONOR', 1, 73999.00, 66800.00, 12,
    '6.71" 120Hz Display (2808x1256) | Snapdragon 8 Elite | 12GB RAM / 512GB Storage | Dual SIM 5G | Android 15 | Tax Paid | Includes Magic Fit Active',
    'شاشة 6.71 بوصة 120 هرتز | معالج سناب دراجون 8 إيليت | رام 12 جيجا / تخزين 512 جيجا | شريحتين 5G | مدفوع الضريبة | يشمل ساعة Magic Fit Active',
    '/images/products/honor-magic-8-pro.jpg', TRUE
),
-- 19
(
    'ELW-ACC-003',
    'YINLAI MagSafe Silicone Case for iPhone 18 Pro Max - Wine Red',
    'جراب سيليكون YINLAI متوافق مع MagSafe لآيفون 18 برو ماكس - نبيتي',
    'YINLAI', 2, 274.00, 160.00, 0,
    'Compatible with iPhone 18 Pro Max (6.9") | Liquid Silicone + PC + Microfibre Lining | MagSafe Strong Magnets | Shockproof & Scratch-Resistant',
    'متوافق مع آيفون 18 برو ماكس (6.9 بوصة) | سيليكون سائل ناعم ببطانة مايكروفايبر | مغناطيس MagSafe قوي | مقاوم للصدمات والخدوش',
    '/images/products/yinlai-iphone18-case.jpg', TRUE
),
-- 20
(
    'ELW-PHN-013',
    'Nothing Phone (3a) Pro 5G (12GB / 256GB) - Black',
    'ناثينج فون 3a برو 5G (12 جيجا / 256 جيجا) - أسود',
    'Nothing', 1, 36449.00, 32500.00, 12,
    '6.77" 120Hz AMOLED (1080x2392) | Snapdragon 7s Gen 3 | 12GB RAM / 256GB Storage | 50MP Front Camera | 5000mAh Battery | IP64 | Bluetooth 5.4 | Android 15',
    'شاشة 6.77 بوصة AMOLED 120 هرتز | معالج سناب دراجون 7s الجيل 3 | رام 12 جيجا / تخزين 256 جيجا | كاميرا أمامية 50 ميجابكسل | بطارية 5000 مللي أمبير | مقاومة IP64',
    '/images/products/nothing-phone-3a-pro.jpg', TRUE
),
-- 21
(
    'ELW-ACC-004',
    'Aulumu 1500D Aramid Magnetic Case for Galaxy Z Fold 8 - Black',
    'جراب أراميد مغناطيسي Aulumu لسامسونج جالاكسي Z Fold 8 - أسود',
    'Aulumu', 2, 4000.00, 3100.00, 0,
    'Compatible with Samsung Galaxy Z Fold 8 | 1500D Aramid Fiber Slim Fit | MagSafe Compatible | Aluminum Camera Protection | Quick Cooling & Temp Sensor Strip',
    'متوافق مع سامسونج جالاكسي Z Fold 8 | ألياف أراميد 1500D نحيفة | متوافق مع MagSafe | حماية كاميرا ألومنيوم | تبريد سريع وشريط استشعار حرارة',
    '/images/products/aulumu-zfold8-case.jpg', TRUE
),
-- 22
(
    'ELW-ACC-005',
    'Joyroom JR-W050 20W Magnetic Wireless Power Bank (10000mAh) - Black',
    'باور بانك لاسلكي مغناطيسي جوي روم JR-W050 بقوة 20 واط (10000 مللي أمبير) - أسود',
    'Joyroom', 2, 924.90, 680.00, 6,
    '10000mAh Li-Polymer | 20W PD Fast Charging | Magnetic Wireless Charge | Built-in Ring Stand | USB Output',
    'سعة 10000 مللي أمبير | شحن سريع 20 واط PD | شحن لاسلكي مغناطيسي | حامل حلقي مدمج',
    '/images/products/joyroom-jr-w050-powerbank.jpg', TRUE
),
-- 23
(
    'ELW-ACC-006',
    'Anker ZOLO A2698 30W GaN USB-C Fast Wall Charger - Black',
    'شاحن جداري أنكر ZOLO بقوة 30 واط GaN منفذ USB-C - أسود',
    'Anker', 2, 449.00, 310.00, 12,
    '30W GaN Fast Charging | Single USB-C Port | PD 3.0 & PowerIQ 3.0 | Compact Travel Design | Compatible with iPhone, Galaxy & iPad',
    'شحن سريع 30 واط بتقنية GaN | منفذ USB-C واحد | تقنية PD 3.0 و PowerIQ 3.0 | تصميم صغير مناسب للسفر',
    '/images/products/anker-zolo-30w.jpg', TRUE
),
-- 24
(
    'ELW-ACC-007',
    'Joyroom JR-QP193 22.5W Power Bank (30000mAh) - Black',
    'باور بانك جوي روم JR-QP193 سعة 30000 مللي أمبير بقوة 22.5 واط - أسود',
    'Joyroom', 2, 1288.00, 950.00, 6,
    '30000mAh Li-Polymer | 22.5W Fast Charging | 2 Inputs & 3 Outputs (USB-C & USB-A) | LCD Battery Display | Charges 3 Devices Simultaneously',
    'سعة 30000 مللي أمبير | شحن سريع 22.5 واط | مدخلين و3 مخارج (USB-C و USB-A) | شاشة LCD لنسبة الشحن | يشحن 3 أجهزة معاً',
    '/images/products/joyroom-jr-qp193.jpg', TRUE
),
-- 25
(
    'ELW-ACC-008',
    'Apple 40W Dynamic Power Adapter (60W Max) - White',
    'شاحن آبل الديناميكي 40 واط (حتى 60 واط) منفذ USB-C - أبيض',
    'Apple', 2, 1899.00, 1450.00, 12,
    '40W Dynamic Output (Up to 60W Max) | USB-C Port | Fast Charging for iPhone, iPad & MacBook | Official Apple Adapter',
    'قدرة ديناميكية 40 واط (حتى 60 واط كحد أقصى) | منفذ USB-C | شحن سريع لأجهزة آيفون وآيباد وماك بوك',
    '/images/products/apple-40w-adapter.jpg', TRUE
),
-- 26
(
    'ELW-AUD-001',
    'Sony WH-CH720N Wireless Noise Cancelling Headphones - Blue',
    'سماعة رأس لاسلكية سوني WH-CH720N مع إلغاء الضوضاء - أزرق',
    'Sony', 3, 4590.00, 3750.00, 12,
    'Over-Ear Bluetooth Wireless | Active Noise Cancellation (ANC) | Built-in Mic for Calls | Model WHCH720N/L | Lightweight Design',
    'سماعة رأس لاسلكية بلوتوث | إلغاء الضوضاء النشط ANC | ميكروفون مدمج للمكالمات | تصميم خفيف ومريح',
    '/images/products/sony-wh-ch720n-blue.jpg', TRUE
),
-- 27
(
    'ELW-EAR-003',
    'CardoO Open-Ear Clip-On Wireless Earbuds - White',
    'سماعة كاردو Open-Ear لاسلكية بتصميم كليب - أبيض',
    'CardoO', 3, 2339.00, 1750.00, 12,
    'Bluetooth 6.0 | 11mm Dynamic Driver | Open-Ear Clip-On Ultra-Lightweight (4.6g) | Up to 7H Playtime | Gaming Mode | USB-C Charging',
    'بلوتوث 6.0 | درايفر ديناميكي 11 مم | تصميم مفتوح خفيف جداً (4.6 جم) | تشغيل حتى 7 ساعات | وضع الألعاب | شحن USB-C',
    '/images/products/cardoo-open-ear-white.jpg', TRUE
),
-- 28
(
    'ELW-EAR-004',
    'HUAWEI FreeBuds 7i ANC Wireless Earbuds - White',
    'سماعة هواوي فري بودز 7i لاسلكية مع إلغاء الضوضاء - أبيض',
    'HUAWEI', 3, 3350.00, 2750.00, 12,
    'Model Conch-T010 | Active Noise Cancellation (ANC) | 55.5mAh Earbuds + 510mAh Charging Case | Bluetooth Wireless',
    'موديل Conch-T010 | إلغاء الضوضاء النشط ANC | بطارية سماعات 55.5 مللي أمبير + علبة 510 مللي أمبير | بلوتوث لاسلكي',
    '/images/products/huawei-freebuds-7i.jpg', TRUE
),
-- 29
(
    'ELW-EAR-005',
    'Oraimo OEB-311 Necklace Lite Wireless Neckband Earphones - Black',
    'سماعة رقبة لاسلكية أورايمو Necklace Lite OEB-311 - أسود',
    'Oraimo', 3, 629.00, 430.00, 6,
    'ENC Call Noise Cancellation | 30H Playtime | Deep Bass & Low Latency | Dual Pairing | Sweat-Resistant Magnetic Earbuds',
    'عزل ضوضاء المكالمات ENC | بطارية حتى 30 ساعة | صوت باس عميق واستجابة سريعة | اقتران مزدوج | مقاومة للتعرق',
    '/images/products/oraimo-necklace-lite.jpg', TRUE
);

-- =========================================================
-- 6. Initial Branch Inventory (87 rows: 29 products x 3 branches)
-- Includes low-stock, out-of-stock (0), and slow-moving (>30d) test cases
-- =========================================================
INSERT INTO branch_inventory (branch_id, product_id, quantity, reorder_level, last_sold_at) VALUES
-- 1. Galaxy A55
(1,  1, 10, 5, NOW()),
(2,  1,  2, 5, NOW()),                                  -- Low-stock (Branch 2)
(3,  1,  7, 5, NOW()),
-- 2. Soundcore R50i
(1,  2, 18, 6, NOW()),
(2,  2, 10, 6, NOW()),
(3,  2, 12, 6, DATE_SUB(NOW(), INTERVAL 45 DAY)),       -- Slow-moving (Branch 3)
-- 3. Galaxy S25 Ultra
(1,  3,  5, 3, NOW()),
(2,  3,  3, 3, NOW()),                                  -- Low-stock (Branch 2)
(3,  3,  2, 3, DATE_SUB(NOW(), INTERVAL 10 DAY)),       -- Low-stock (Branch 3)
-- 4. Galaxy S26+
(1,  4,  6, 3, NOW()),
(2,  4,  4, 3, DATE_SUB(NOW(), INTERVAL 5 DAY)),
(3,  4,  0, 3, DATE_SUB(NOW(), INTERVAL 20 DAY)),       -- Out of stock (Branch 3)
-- 5. Galaxy A36 5G
(1,  5, 12, 5, NOW()),
(2,  5,  9, 5, NOW()),
(3,  5,  8, 5, NOW()),
-- 6. Apple iPad (A16)
(1,  6,  4, 2, DATE_SUB(NOW(), INTERVAL 3 DAY)),
(2,  6,  2, 2, DATE_SUB(NOW(), INTERVAL 12 DAY)),       -- Low-stock (Branch 2)
(3,  6,  3, 2, DATE_SUB(NOW(), INTERVAL 40 DAY)),       -- Slow-moving (Branch 3)
-- 7. iPhone 17
(1,  7,  7, 3, NOW()),
(2,  7,  5, 3, NOW()),
(3,  7,  4, 3, NOW()),
-- 8. Apple AirTag
(1,  8, 15, 5, NOW()),
(2,  8, 10, 5, DATE_SUB(NOW(), INTERVAL 50 DAY)),       -- Slow-moving (Branch 2)
(3,  8,  6, 5, DATE_SUB(NOW(), INTERVAL 8 DAY)),
-- 9. Apple Watch Series 11
(1,  9,  6, 3, NOW()),
(2,  9,  1, 3, DATE_SUB(NOW(), INTERVAL 2 DAY)),        -- Low-stock (Branch 2)
(3,  9,  4, 3, DATE_SUB(NOW(), INTERVAL 15 DAY)),
-- 10. AirPods 4 ANC
(1, 10,  9, 4, NOW()),
(2, 10,  6, 4, NOW()),
(3, 10,  5, 4, NOW()),
-- 11. iPhone 18 Pro Max (1TB)
(1, 11,  3, 2, NOW()),
(2, 11,  1, 2, DATE_SUB(NOW(), INTERVAL 14 DAY)),       -- Low-stock (Branch 2)
(3, 11,  0, 2, NULL),                                   -- Out of stock (Branch 3)
-- 12. iPhone Air
(1, 12,  5, 3, NOW()),
(2, 12,  4, 3, NOW()),
(3, 12,  3, 3, NOW()),
-- 13. iLodn MagSafe Wallet
(1, 13, 30, 10, NOW()),
(2, 13, 22, 10, NOW()),
(3, 13, 18, 10, NOW()),
-- 14. Redmi Note 15 Pro 5G
(1, 14, 14, 5, NOW()),
(2, 14, 11, 5, NOW()),
(3, 14,  9, 5, NOW()),
-- 15. Redmi A7 Pro
(1, 15, 20, 6, NOW()),
(2, 15, 16, 6, NOW()),
(3, 15, 15, 6, NOW()),
-- 16. HONOR X9d 5G
(1, 16, 10, 4, NOW()),
(2, 16,  7, 4, NOW()),
(3, 16,  6, 4, NOW()),
-- 17. HONOR 600 Pro 5G
(1, 17,  4, 2, DATE_SUB(NOW(), INTERVAL 4 DAY)),
(2, 17,  3, 2, DATE_SUB(NOW(), INTERVAL 6 DAY)),
(3, 17,  2, 2, DATE_SUB(NOW(), INTERVAL 35 DAY)),       -- Low-stock & Slow-moving
-- 18. HONOR Magic 8 Pro 5G
(1, 18,  3, 2, NOW()),
(2, 18,  2, 2, DATE_SUB(NOW(), INTERVAL 9 DAY)),
(3, 18,  1, 2, DATE_SUB(NOW(), INTERVAL 55 DAY)),       -- Low-stock & Slow-moving
-- 19. YINLAI Silicone Case
(1, 19, 25, 8, NOW()),
(2, 19, 15, 8, NOW()),
(3, 19,  4, 8, NOW()),                                  -- Low-stock (Branch 3)
-- 20. Nothing Phone (3a) Pro
(1, 20,  8, 3, NOW()),
(2, 20,  5, 3, NOW()),
(3, 20,  4, 3, NOW()),
-- 21. Aulumu Aramid Case
(1, 21,  6, 3, DATE_SUB(NOW(), INTERVAL 48 DAY)),       -- Slow-moving (Branch 1)
(2, 21,  3, 3, DATE_SUB(NOW(), INTERVAL 60 DAY)),       -- Low-stock & Slow-moving
(3, 21,  2, 3, NULL),
-- 22. Joyroom JR-W050 Power Bank
(1, 22, 16, 6, NOW()),
(2, 22, 12, 6, NOW()),
(3, 22, 10, 6, NOW()),
-- 23. Anker ZOLO 30W Charger
(1, 23, 24, 8, NOW()),
(2, 23, 18, 8, NOW()),
(3, 23,  5, 8, NOW()),                                  -- Low-stock (Branch 3)
-- 24. Joyroom JR-QP193 Power Bank
(1, 24, 14, 5, NOW()),
(2, 24,  9, 5, NOW()),
(3, 24,  8, 5, NOW()),
-- 25. Apple 40W Dynamic Adapter
(1, 25, 12, 5, NOW()),
(2, 25,  7, 5, NOW()),
(3, 25,  6, 5, NOW()),
-- 26. Sony WH-CH720N Headphones
(1, 26,  7, 3, NOW()),
(2, 26,  4, 3, DATE_SUB(NOW(), INTERVAL 11 DAY)),
(3, 26,  5, 3, DATE_SUB(NOW(), INTERVAL 38 DAY)),       -- Slow-moving (Branch 3)
-- 27. CardoO Open-Ear Earbuds
(1, 27, 10, 4, NOW()),
(2, 27,  8, 4, NOW()),
(3, 27,  6, 4, NOW()),
-- 28. HUAWEI FreeBuds 7i
(1, 28,  9, 4, NOW()),
(2, 28,  3, 4, NOW()),                                  -- Low-stock (Branch 2)
(3, 28,  7, 4, NOW()),
-- 29. Oraimo OEB-311 Neckband
(1, 29, 25, 8, NOW()),
(2, 29, 20, 8, NOW()),
(3, 29, 18, 8, NOW());

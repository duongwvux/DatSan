-- TV5: vai trò PLAYER đổi thành MEMBER (Q02) và thêm trường hồ sơ khi đăng ký (Q03).
-- Đánh số 9 để chạy sau V8 (đánh giá, TV1); V6/V7 đang để dành cho nhánh đặt sân của TV2.
-- Chỉ dùng cú pháp chạy được trên cả PostgreSQL và H2 (test).

ALTER TABLE user_roles DROP CONSTRAINT ck_user_roles_role;

UPDATE user_roles SET role = 'MEMBER' WHERE role = 'PLAYER';

ALTER TABLE user_roles
    ADD CONSTRAINT ck_user_roles_role CHECK (role IN ('MEMBER', 'OWNER', 'ADMIN'));

-- Để trống được: tài khoản cũ và tài khoản tạo từ Google chưa có các trường này.
ALTER TABLE users ADD COLUMN gender VARCHAR(30);
ALTER TABLE users ADD COLUMN date_of_birth DATE;
ALTER TABLE users ADD COLUMN contact_address VARCHAR(255);

ALTER TABLE users
    ADD CONSTRAINT ck_users_gender CHECK (gender IN ('MALE', 'FEMALE', 'OTHER'));

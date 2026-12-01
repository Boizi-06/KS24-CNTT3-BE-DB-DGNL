-- F1. Lệnh CREATE TABLE employees (xem đề). Chỉ tạo bảng employees, không sửa bảng có sẵn.
CREATE TABLE employees(
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    role VARCHAR(50)  CHECK (role IN ('CASHIER','MANAGER','TECHICIAN')) ,
    room_id INT  ,
    salary BIGINT NOT NULL CHECK (salary >= 4000000),
    hired_at DATE  NOT NULL DEFAULT CURRENT_DATE,
    FOREIGN KEY (room_id) REFERENCES rooms(id)
);
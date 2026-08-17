# Return & Refund Platform - Updated Local Requirements (Phase 3)

This project now uses a **dual database** local stack:

- **MySQL Community Server (ZIP setup)** for transactional return data
- **MongoDB Community Edition** for return audit timeline/events

## 1. Install Requirements

### A) MySQL (ZIP setup on Windows)

1. Download MySQL Community ZIP (no installer) from MySQL official site.
2. Extract to a stable folder, for example:
	- `C:\Tools\mysql-8.4.x-winx64`
3. Create `my.ini` inside the MySQL folder with basic config:

```ini
[mysqld]
port=3306
basedir=C:/Tools/mysql-8.4.x-winx64
datadir=C:/Tools/mysql-8.4.x-winx64/data
default_authentication_plugin=mysql_native_password
```

4. Initialize database files (run in PowerShell as Admin):

```powershell
cd C:\Tools\mysql-8.4.x-winx64\bin
.\mysqld --initialize-insecure
```

5. Install and start MySQL service:

```powershell
.\mysqld --install MySQL80
net start MySQL80
```

6. Create app database and user:

```powershell
.\mysql -u root
CREATE DATABASE IF NOT EXISTS return_refund_db;
CREATE USER IF NOT EXISTS 'rr_user'@'localhost' IDENTIFIED BY 'rr_password';
GRANT ALL PRIVILEGES ON return_refund_db.* TO 'rr_user'@'localhost';
FLUSH PRIVILEGES;
EXIT;
```

### B) MongoDB Community Edition

1. Install MongoDB Community Edition.
2. Start MongoDB service (or run mongod manually).
3. Confirm Mongo is running:

```powershell
mongosh --eval "db.runCommand({ ping: 1 })"
```

Expected output includes `ok: 1`.

## 2. Backend Environment Variables

Set these before running backend (or put them in your run config):

```powershell
$env:SPRING_DATASOURCE_URL='jdbc:mysql://localhost:3306/return_refund_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC'
$env:SPRING_DATASOURCE_USERNAME='rr_user'
$env:SPRING_DATASOURCE_PASSWORD='rr_password'
$env:SPRING_DATA_MONGODB_URI='mongodb://localhost:27017/return_refund_audit'
```

## 3. Run Locally

### Terminal 1 (Backend)

```powershell
cd backend
mvn spring-boot:run
```

### Terminal 2 (Express API)

```powershell
cd express-api
npm install
npm start
```

### Terminal 3 (Frontend)

```powershell
cd frontend
npm install
npm run dev
```

## 4. API Checks for Phase 3

1. Create return:
	- `POST http://localhost:3000/api/returns`
2. Update status:
	- `PUT http://localhost:3000/api/returns/{id}/status`
3. Read audit events:
	- `GET http://localhost:8080/api/returns/{id}/events`

If MongoDB is running, the events endpoint returns a list of timeline entries.

## 5. What Changed in Phase 3

- MySQL is now the primary database for return records.
- MongoDB stores audit trail documents for return lifecycle events.
- New backend endpoint added:
  - `GET /api/returns/{id}/events`

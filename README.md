# Daily Collection Management System

React + Spring Boot application for shop/customer daily savings collection, pending tracking, loans, EMI payments, and notifications.

## Stack

- Frontend: React + Vite, React Router, Tailwind CSS
- Backend: Spring Boot, Java 21, Spring Security, JWT
- Database: MySQL

## Main Folders

```text
backend/
  src/main/java/...
  src/main/resources/...
frontend/src/
  components/
  context/
  hooks/
  layouts/
  pages/
  routes/
  services/
  utils/
```

## Setup

### Backend (Spring Boot + MySQL)

1. Ensure MySQL is running on port `3306`.
2. The backend creates the `daily_collection` database when the configured MySQL user has permission. Local defaults are `root` / `root`; override them with `DB_USERNAME` and `DB_PASSWORD`.
3. In the `backend` folder, run:
   ```bash
   mvn spring-boot:run
   ```

### Frontend (React)

1. In the `frontend` folder, install dependencies:
   ```bash
   npm install
   ```
2. Run the development server:
   ```bash
   npm run dev
   ```

The frontend uses `http://localhost:8080/api` by default. Set `VITE_API_BASE_URL` to override it. Cloudinary uploads require `VITE_CLOUDINARY_CLOUD_NAME` and `VITE_CLOUDINARY_UPLOAD_PRESET`.

## Current scope

- Email/password JWT authentication with `ADMIN` and `COLLECTOR` roles.
- MySQL-backed customers, Bachat, daily collections, loans, EMI payments, penalties, dashboard/report data, fixed deposits, and settings.
- Cloudinary stores images; their URLs are persisted with the related MySQL data.
- Data refreshes on page load. Real-time listeners, password reset, and notifications are intentionally disabled for now.

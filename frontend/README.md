# Daily Collection Frontend

React frontend for the Daily Collection Management System. Authentication and data access use the Spring Boot REST API; images are uploaded to Cloudinary.

## Stack

- React + Vite
- React Router
- Tailwind CSS
- Spring Boot REST API with JWT authentication
- MySQL persistence
- Cloudinary image storage
- React Hot Toast and React Icons

## Setup

Create a `.env.local` when overrides are needed:

```env
VITE_API_BASE_URL=http://localhost:8080/api
VITE_CLOUDINARY_CLOUD_NAME=your-cloud-name
VITE_CLOUDINARY_UPLOAD_PRESET=your-unsigned-upload-preset
```

Then run:

```bash
npm install
npm run dev
```

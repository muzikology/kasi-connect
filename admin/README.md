# Admin portal

The React and TypeScript admin portal supports listing moderation, reports and
agent management.

## Local development

```powershell
npm install
npm run dev
```

The Vite development server proxies `/api` to `http://localhost:8081` by
default. Set `API_URL` to override the local backend address.

## Deploy on Railway

Create a separate Railway service from this repository:

- Root Directory: `/admin`
- Builder: Dockerfile
- Dockerfile Path: `Dockerfile`
- Public Networking: generate a domain
- Runtime variable `API_BASE_URL`: the backend public URL ending in `/api/v1`,
  for example `https://kasiconnect-production.up.railway.app/api/v1`

After generating the admin domain, add that exact HTTPS origin to the backend
service's `APP_CORS_ALLOWED_ORIGIN_PATTERNS` variable. For example:

```text
https://your-admin-domain.up.railway.app
```

Redeploy both services after changing variables. Keep the admin portal behind
an HTTPS Railway domain and do not enable permissive wildcard CORS for the
production API.

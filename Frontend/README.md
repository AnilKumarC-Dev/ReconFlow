# ReconFlow frontend

React, TypeScript, and Vite frontend for the ReconFlow trade reconciliation MVP.

## Run locally

```sh
npm install
npm run dev
```

The Vite development server proxies `/api` requests to the run service at `http://localhost:8081`. Start the backend services and PostgreSQL first; see [Backend README](../Backend/README.md) for service configuration. To use a different API origin, set `VITE_API_BASE_URL` in a local `.env` file, for example:

```sh
VITE_API_BASE_URL=http://localhost:8081
```

The dashboard, import, results, exception review, reports, and run history screens load live API data. CSV validation in the browser is an early convenience check; the import service performs authoritative validation when the files are uploaded.

The exception suggestion endpoint currently returns deterministic local rules-based guidance. It does not send trade data to an external AI provider.

## Validate

```sh
npm run lint
npm run build
```

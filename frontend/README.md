# StoreFlow — Frontend

React 19 + TypeScript + Vite 8 + Tailwind CSS v4. Consume la API de StoreFlow (`../`, ver el README de la raíz del repo).

Documentación completa (stack, cómo correrlo, estructura, decisiones de diseño): ver la sección **🖥️ Frontend** en el `README.md` de la raíz del repo.

Inventario pantalla por pantalla: `../StoreFlow-pantallas-a-disenar.md`.

## Quick start

```bash
npm install
cp .env.example .env   # VITE_API_URL, por defecto http://localhost:8080
npm run dev             # http://localhost:5173
```

## Scripts

- `npm run dev` — servidor de desarrollo con HMR.
- `npm run build` — `tsc -b && vite build`.
- `npm run lint` — `oxlint`.
- `npm run preview` — sirve el build de producción localmente.

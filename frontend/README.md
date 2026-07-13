# Atelier Frontend

Vue 3 + Vite frontend for the Ai-chat-demo Spring Boot backend.

## Stack

- **Vue 3** (Composition API + `<script setup>`)
- **Vite 5** (dev server + build)
- **Vue Router 4** (multi-page ready, currently 1 route)
- **@phosphor-icons/vue** (icon library, taste-skill compliant)
- Vanilla CSS + CSS variables (no Tailwind, no UI lib)

## Layout

```
frontend/
├─ index.html              Vite entry
├─ vite.config.js          Dev proxy /api -> localhost:8080
├─ package.json
└─ src/
   ├─ main.js              App bootstrap
   ├─ App.vue              Root shell
   ├─ router/index.js      Route table (extend here)
   ├─ api/
   │  └─ chat.js           Backend clients (add new endpoints here)
   ├─ composables/
   │  └─ useChatStream.js  Stream/SSE state machine
   ├─ views/
   │  └─ ChatView.vue      / route
   ├─ components/
   │  ├─ layout/           Shared chrome (BrandHeader, ...)
   │  └─ chat/             Chat feature (MessageList, ChatInput, ...)
   └─ styles/
      ├─ tokens.css        Design tokens (single source of truth)
      └─ main.css          Reset, fonts, scrollbars
```

## Adding a new feature

1. Add a route in `src/router/index.js`
2. Create `src/views/XxxView.vue`
3. Create components under `src/components/<feature>/`
4. If it talks to the backend, add an API function in `src/api/<feature>.js`
5. If it has reusable state, add `src/composables/use<X>.js`

## Dev

```bash
cd frontend
npm install
npm run dev
```

App runs at `http://localhost:5173`. The Vite proxy forwards `/api/*` to
`http://localhost:8080/*`, so the Spring Boot backend must be running.

## Backend expectations

| Endpoint  | Method | Form params                       | Response                         |
|-----------|--------|-----------------------------------|----------------------------------|
| `/seq`    | POST   | `memoryId`, `userMessage`         | `text/event-stream` (SSE chunks) |

The frontend POSTs to `/api/seq`; the proxy strips `/api`. The backend
controller should be mapped like:

```java
@PostMapping(value = "/seq", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
public SseEmitter seq(@RequestParam String memoryId,
                      @RequestParam String userMessage) { ... }
```

## Fonts

Geist Variable and Geist Mono are loaded via `@font-face` from
`public/fonts/` (woff2). Download from <https://fontsource.org/variable/geist>
and <https://fontsource.org/variable/geist-mono>, drop the `.woff2` files
into `public/fonts/`. The CSS is already wired up in `src/styles/main.css`.

## Build

```bash
npm run build
```

Output goes to `dist/`. In production, serve `dist/` from any static host
and reverse-proxy `/api` to the Spring Boot service.
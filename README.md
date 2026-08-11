# Money Transfer — an Envoy Proxy example

A small money-transfer app used as a vehicle for learning **Envoy Proxy**. The
interesting part of this repo is `bank-envoy/envoy.yaml`: a single Envoy front
proxy that sits in front of a Vite dev server and a Spring Boot API and presents
them to the browser as **one origin on one port**.

The banking app itself is deliberately boring — three in-memory accounts, a
transfer form, a transaction list. It exists so there is real traffic (XHR,
JSON, WebSockets) flowing through the proxy.

```
                       ┌─────────────────────────────────────────┐
   browser             │  Envoy  (container, listener :10000)     │
   http://localhost:10000 ──────►                                 │
                       │   route /api  ──────► cluster "backend"  │──► host:8080  Spring Boot
                       │   route /     ──────► cluster "frontend" │──► host:5173  Vite dev server
                       │   (+ websocket upgrade for Vite HMR)     │
                       └─────────────────────────────────────────┘
```

Everything the browser sees comes from `localhost:10000`. The API and the UI
never talk to each other directly, and the browser never learns that ports 8080
and 5173 exist.

---

## Why put Envoy in front at all?

Without a proxy, the UI on `:5173` calling an API on `:8080` is a cross-origin
request: you need CORS headers, credentials get awkward, and the front end has
to be configured with an absolute API base URL that differs per environment.

With Envoy in front, `bank-ui/src/api.ts` simply does:

```ts
const BASE = '/api';
```

Same origin, no CORS, no environment-specific base URL. Path-based routing at the
edge is exactly what an API gateway / ingress does in production — this repo is
that pattern shrunk to a laptop.

---

## The Envoy config, block by block

`bank-envoy/envoy.yaml` is a **static** bootstrap config: no xDS control plane,
no dynamic discovery. Envoy reads the whole world from this one file at startup.
Top level is `static_resources`, which holds two things: **listeners** (where
traffic comes in) and **clusters** (where traffic goes out).

### 1. The listener

```yaml
listeners:
  - name: edge
    address:
      socket_address: { address: 0.0.0.0, port_value: 10000 }
```

Envoy binds `0.0.0.0:10000` inside the container. `0.0.0.0` rather than
`127.0.0.1` matters: bound to loopback, the listener would be unreachable from
outside the container even with `-p 10000:10000`.

### 2. Filter chain → HTTP Connection Manager

A listener on its own only knows about L4 connections. The
`http_connection_manager` (HCM) network filter is what turns a byte stream into
parsed HTTP requests that can be routed on method, path, and headers.

```yaml
filters:
  - name: envoy.filters.network.http_connection_manager
    typed_config:
      "@type": type.googleapis.com/envoy.extensions.filters.network.http_connection_manager.v3.HttpConnectionManager
      stat_prefix: edge
```

* `stat_prefix: edge` — prefixes every stat this HCM emits (`http.edge.downstream_rq_total`, …), so metrics stay distinguishable when there are several listeners.
* `"@type"` — Envoy config is protobuf; typed_config blocks must name their message type explicitly.

### 3. WebSocket upgrades (this is what makes Vite HMR work)

```yaml
upgrade_configs:
  - upgrade_type: websocket
```

HTTP/1.1 `Upgrade: websocket` requests are rejected by the HCM unless the
upgrade type is explicitly allowed. Vite's hot-module-reload channel is a
WebSocket, so without these two lines the UI loads fine but silently stops
live-reloading.

The other half of that lives in `bank-ui/vite.config.ts`:

```ts
server: {
  host: true,            // listen on 0.0.0.0 so the container can reach the dev server
  hmr: { clientPort: 10000 },  // tell the browser to open the HMR socket to Envoy, not Vite
}
```

Vite normally injects its own port (5173) into the client-side HMR script. Since
the browser only knows about Envoy, `clientPort` has to be overridden to 10000.
This is the classic "proxy in front of a dev server" gotcha.

### 4. Routing

```yaml
routes:
  - match: { prefix: "/api" }
    route: { cluster: backend }
  - match: { prefix: "/" }
    route: { cluster: frontend }
```

Routes are evaluated **top to bottom, first match wins** — not longest-prefix.
`prefix: "/"` matches literally everything, so it must stay last; move it above
`/api` and the API becomes unreachable. Note also that the prefix is *not*
stripped: `/api/accounts` arrives at Spring Boot as `/api/accounts`, which is
what `@RequestMapping("/api")` expects. Use `prefix_rewrite` when the upstream
does not want the prefix.

`domains: ["*"]` on the virtual host means routing is by path only; a real edge
would host several virtual hosts keyed on `Host`.

### 5. The router filter

```yaml
http_filters:
  - name: envoy.filters.http.router
```

The HTTP filter chain is where auth, rate limiting, CORS, JWT validation, fault
injection, etc. would be inserted. `router` is the terminal filter that actually
performs the upstream call — it must always be last, and a chain without it
drops every request.

### 6. Clusters

```yaml
clusters:
  - name: backend
    type: STRICT_DNS
    dns_lookup_family: V4_ONLY
    load_assignment: { ... host.docker.internal:8080 }
```

* **`STRICT_DNS`** — Envoy re-resolves the hostname on an interval and keeps the cluster's endpoint list in sync with DNS. Contrast with `STATIC` (fixed IPs) and `LOGICAL_DNS` (one connection-time resolution, for large-fanout services).
* **`dns_lookup_family: V4_ONLY`** — pins resolution to A records. `host.docker.internal` can resolve to an IPv6 address that nothing is listening on, which shows up as confusing upstream connect failures.
* **`host.docker.internal`** — Envoy runs in a container, the API and dev server run on the host. This is Docker Desktop's hostname for "the host machine" (on Linux, add `--add-host=host.docker.internal:host-gateway`).

Each cluster here has a single endpoint, so load balancing is a no-op — but the
`load_assignment` → `endpoints` → `lb_endpoints` nesting is what you would grow
to add a second backend replica and watch round-robin distribute traffic.

---

## Seeing the proxy actually do something

The backend sets a response header in
`bank/src/main/java/com/vppersonal/bank/bank/web/ServedByFilter.java`:

```java
response.setHeader("X-Served-By", hostname);
```

The UI reads it and renders `served by <hostname>` in the header. That value can
only come from the Spring Boot process, so if it appears in a page loaded from
`:10000`, the whole chain — browser → Envoy → `/api` route → backend cluster —
is working. Add a second backend endpoint to the cluster and the value flips
between hostnames as Envoy load balances.

---

## Running it

Three processes: API, dev server, proxy. Start them in three terminals.

**Prerequisites:** JDK 25, Node.js, Docker.

```bash
# 1) API on :8080
cd bank && ./mvnw spring-boot:run

# 2) UI dev server on :5173
cd bank-ui && npm install && npm run dev

# 3) Envoy on :10000  — run this one from inside bank-envoy/
cd bank-envoy
docker run --rm -it \
  -p 10000:10000 \
  --add-host=host.docker.internal:host-gateway \
  -v "$(pwd)/envoy.yaml:/etc/envoy/envoy.yaml:ro" \
  envoyproxy/envoy:v1.39-latest \
  -c /etc/envoy/envoy.yaml
```

Note the third command uses `$(pwd)/envoy.yaml`, so it must be run from the
`bank-envoy/` directory. What each flag is doing:

* `-p 10000:10000` — publishes the listener from §1 to the host, which is why `0.0.0.0` rather than `127.0.0.1` matters there.
* `--add-host=host.docker.internal:host-gateway` — makes the hostname in both clusters resolve to the host machine. Docker Desktop (macOS/Windows) provides it automatically; on Linux this flag is what creates it. Harmless to pass everywhere, so it is included by default here.
* `:ro` — mounts the config read-only. Envoy never writes it, and this makes that explicit.
* `-c /etc/envoy/envoy.yaml` — points Envoy at the config. That is also the image's default path, so `-c` is redundant with this mount, but stating it explicitly means the command still works if you mount somewhere else.
* `-it` — keeps Envoy's log stream attached to the terminal; `Ctrl-C` stops it. Every routing decision and upstream failure shows up here, which is most of the debugging loop.

Any recent `envoyproxy/envoy` tag works — the config uses only stable v3 APIs.
To check a config edit without starting the proxy, add `--mode validate` to the
same command.

Then open **http://localhost:10000**. Opening `:5173` directly also renders the
UI, but its `/api` calls fail — Vite has no idea what `/api` is. That failure is
the proof that the app only works *through* the proxy.

Quick check from the shell:

```bash
curl -i localhost:10000/api/accounts     # JSON + X-Served-By, via the backend cluster
curl -i localhost:10000/                 # Vite's index.html, via the frontend cluster
```

---

## Things to try next

The fastest way to learn Envoy here is to edit `envoy.yaml`, restart the
container, and watch the behaviour change:

* **Add the admin interface** (`admin: { address: { socket_address: { address: 0.0.0.0, port_value: 9901 }}}`) and explore `/stats`, `/clusters`, `/config_dump`.
* **Access logs** — add `access_log` to the HCM and watch every routing decision.
* **Timeouts & retries** — `route: { timeout: 2s, retry_policy: { retry_on: 5xx, num_retries: 3 } }`, then make the transfer endpoint slow or flaky.
* **Load balancing** — run a second API on 8081, add it as a second `lb_endpoint`, and watch `X-Served-By` alternate.
* **Circuit breaking / outlier detection** — kill the API and observe how Envoy ejects the endpoint instead of hanging.
* **Header manipulation** — `request_headers_to_add` / `response_headers_to_add` on the route.
* **Rate limiting or fault injection** — insert the filter *before* `envoy.filters.http.router` in the chain.
* **TLS termination** — add a `transport_socket` to the listener and serve the whole app over HTTPS on one port.

---

## Repo layout

```
bank-envoy/envoy.yaml   ← the point of this repo: static Envoy front-proxy config
bank/                   Spring Boot API — in-memory accounts, transfers, transactions
bank-ui/                Vite + TypeScript UI (no framework), calls /api
```

### The API, briefly

Seeded with three in-memory accounts (`acc-001` Ada Lovelace, `acc-002` Alan
Turing, `acc-003` Grace Hopper). State is a `ConcurrentHashMap`; restarting the
API resets everything.

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/api/accounts` | list accounts |
| GET | `/api/accounts/{id}` | one account |
| GET | `/api/accounts/{id}/transactions` | that account's ledger |
| POST | `/api/transfers` | `{fromAccountId, toAccountId, amount}` → debit + credit pair |

Transfers validate the accounts exist and that funds are sufficient; failures
come back as JSON errors from `GlobalExceptionHandler` and are surfaced in the
UI.

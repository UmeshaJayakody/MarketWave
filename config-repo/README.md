# config-repo

Configuration served by `backend/infra/config-server` (Spring Cloud Config, `native` backend locally;
use a Git backend in production so every change is reviewed and versioned).

| File | Applies to |
|------|-----------|
| `application.yml` | every service |
| `application-<profile>.yml` | every service running that profile (`json-logs`, `test`) |
| `<service>.yml` | one service |

Change a value at runtime without restarting anything:

```bash
# edit a file here, then broadcast a refresh to all instances over Kafka (Spring Cloud Bus)
curl -X POST http://localhost:8888/actuator/busrefresh
```

Only beans annotated `@RefreshScope` (and `@ConfigurationProperties` beans) pick up new values.
Never commit secrets: use `${ENV_VAR}` placeholders.

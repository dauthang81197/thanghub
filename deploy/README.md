# Deploy (k3s)

Pipeline: `.github/workflows/ci-cd.yml`. On every push to `main`: test, build and push images
to Docker Hub, then deploy to the `thanghub` namespace over SSH.

## GitHub configuration

Secrets (Settings → Secrets and variables → Actions): `DOCKERHUB_USERNAME`, `DOCKERHUB_TOKEN`,
`SSH_HOST`, `SSH_USER`, `SSH_KEY`, `SSH_KNOWN_HOSTS`, `DB_PASSWORD`, `JWT_SECRET`,
`GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `ALLOWED_EMAIL`, `ANTHROPIC_API_KEY` (optional: without
it the expense chat answers "not configured"). Optional variable `ANTHROPIC_MODEL` (default
`claude-sonnet-5-5`) picks another model.
Variable: `APP_URL` (e.g. `https://hub.example.com`, no trailing slash).

Nothing secret lives in this repository (it is public).

## One-time server step

The expense chat uploads photos: if the proxy in front limits request bodies, allow at least 6 MB.

HTTPS is terminated by nginx-proxy-manager (ports 80/443 are taken): add a Proxy Host for your
domain → `http://127.0.0.1:30180`, enable SSL, tick *Websockets support* off, *Force SSL* on.
The Google OAuth client must list `<APP_URL>/login/oauth2/code/google` as an authorized redirect URI.

## Restore a backup

```bash
kubectl -n thanghub exec -i postgres-0 -- psql -U thanghub -d thanghub < <(gunzip -c /var/backups/thanghub/<file>.sql.gz)
```
Test it on a scratch database before you need it.

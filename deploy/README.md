# Deploy (k3s)

Pipeline: `.github/workflows/ci-cd.yml`. On every push to `main`: test, build and push images
to Docker Hub, then deploy to the `thanghub` namespace over SSH.

## GitHub configuration

Secrets (Settings → Secrets and variables → Actions): `DOCKERHUB_USERNAME`, `DOCKERHUB_TOKEN`,
`SSH_HOST`, `SSH_USER`, `SSH_KEY`, `SSH_KNOWN_HOSTS`, `DB_PASSWORD`, `JWT_SECRET`,
`GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `ALLOWED_EMAIL`, `ANTHROPIC_API_KEY` (optional: without
it the assistant chat answers "not configured"). Optional variable `ANTHROPIC_MODEL` (default
`claude-sonnet-5-5`) picks another model. Optional secret `DB_RO_PASSWORD`: a long random password for
the read-only database login the assistant runs analysis queries with (`thanghub_ro`, sees only schema
`ai`); without it everything else in the chat still works.
Secret `EXPENSE_PIN`: the code that uncovers salary figures on screen (and opens the chat); without it
they stay covered.
Optional secrets for book PDFs: `R2_ENDPOINT`, `R2_ACCESS_KEY_ID`, `R2_SECRET_ACCESS_KEY`,
`R2_BUCKET` (see below; with any of them missing, the PDF calls answer 503).
Variable: `APP_URL` (e.g. `https://hub.example.com`, no trailing slash).

Nothing secret lives in this repository (it is public).

## One-time server step

Book PDFs and course videos are uploaded through the app: if the proxy in front limits request bodies,
allow at least 501 MB (course videos go up to 500 MB, book PDFs 50 MB, the expense chat 6 MB).

HTTPS is terminated by nginx-proxy-manager (ports 80/443 are taken): add a Proxy Host for your
domain → `http://127.0.0.1:30180`, enable SSL, tick *Websockets support* off, *Force SSL* on.
The Google OAuth client must list `<APP_URL>/login/oauth2/code/google` as an authorized redirect URI.
For Google Calendar sync also list `<APP_URL>/api/v1/calendar/google/callback`, enable the Google Calendar API,
and see the root README for the consent screen settings.

## Book PDFs on Cloudflare R2

1. In Cloudflare → R2, create a bucket. Leave public access off.
2. Create an R2 API token with *Object Read & Write*, limited to that bucket.
3. Set `R2_ENDPOINT` (`https://<account-id>.r2.cloudflarestorage.com`, without the bucket name),
   `R2_ACCESS_KEY_ID`, `R2_SECRET_ACCESS_KEY` and `R2_BUCKET` in `.env` locally, and as GitHub
   secrets for the server.

The database backup does **not** contain the PDF files. A file that was deleted or replaced in the
app is gone, and restoring an old dump can bring back books that point at files no longer there.

## Expense workbook backups

With the same four `R2_*` settings the server uploads an Excel file of the expense data under
`backup/expense/` a few minutes after it changes, one per day, keeping the newest 30 days. The
cluster sets `EXPENSE_BACKUP_AUTO=true`; leave it unset elsewhere, so a developer's machine holding
the same keys cannot overwrite those files. The file holds entries and the savings plan, not budgets,
goals or other modules: it does not replace the database backup.

## Restore a backup

```bash
kubectl -n thanghub exec -i postgres-0 -- psql -U thanghub -d thanghub < <(gunzip -c /var/backups/thanghub/<file>.sql.gz)
```
Test it on a scratch database before you need it.

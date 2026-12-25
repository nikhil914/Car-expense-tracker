# Automatic upload to internal testing

The Release workflow (`.github/workflows/release.yml`) uploads the signed phone bundle (`ae.redbrickdev.sayyara`) to the Play internal testing track. It signs in with Workload Identity Federation, so no JSON key is stored in GitHub.

## Releasing

1. Raise `versionCode` and `versionName` in both `app/build.gradle.kts` and `automotive/build.gradle.kts`. The two files must match.
2. Merge to `main`.

**Every release needs a higher `versionCode`.** Play rejects a code it has already received, on any track, even if that release was never rolled out.

A push to `main` that changes either build file starts the workflow. If the GitHub release for that `versionName` already exists, it stops within seconds.

| Run | GitHub release | Play upload |
|---|---|---|
| Push to `main` with a new version, or a new `v*` tag | Yes | Yes |
| Push to `main`, release already exists | No | No |
| Manual, `publish` on, new version | Yes | Yes |
| Manual, `play_upload` ticked | Only if it does not exist yet and `publish` is on | Yes |
| Manual, `publish` off, `play_upload` off | No, signed files are kept as a run artifact | No |

If the Play step fails after the GitHub release was created, fix the cause and run the workflow by hand with `play_upload` ticked. Merging again does not retry it.

The workflow stops before publishing if a bundle does not carry the Play upload key, so a debug build is never uploaded. The automotive bundle is not uploaded: it has the same package name and version code.

R8 is off, so there is no mapping file. When `isMinifyEnabled` is turned on for `app`, add this to the upload step:

```yaml
mappingFile: app/build/outputs/mapping/release/mapping.txt
```

## Actions minutes

Put `[skip ci]` in the message of commits that change only workflows or docs. Never put it in a commit or squash message that carries a version bump, because GitHub then skips the release too.

## One-time setup

### Google Cloud

Run in Cloud Shell. Fill in the first three lines. Use the project ID, not the number.

```bash
PROJECT_ID=<project id>
POOL=<workload identity pool>
SA=<service account email>
REPO=nikhil914/Car-expense-tracker
gcloud config set project "$PROJECT_ID"
gcloud services enable androidpublisher.googleapis.com iamcredentials.googleapis.com sts.googleapis.com
PROJECT_NUMBER=$(gcloud projects describe "$PROJECT_ID" --format='value(projectNumber)')
gcloud iam workload-identity-pools providers create-oidc sayyara \
  --location=global --workload-identity-pool="$POOL" \
  --issuer-uri="https://token.actions.githubusercontent.com" \
  --attribute-mapping="google.subject=assertion.sub,attribute.repository=assertion.repository" \
  --attribute-condition="assertion.repository=='$REPO'"
gcloud iam service-accounts add-iam-policy-binding "$SA" \
  --role=roles/iam.workloadIdentityUser \
  --member="principalSet://iam.googleapis.com/projects/$PROJECT_NUMBER/locations/global/workloadIdentityPools/$POOL/attribute.repository/$REPO"
gcloud iam workload-identity-pools providers list --workload-identity-pool="$POOL" --location=global --format='value(name)'
```

`REPO` is case sensitive.

### GitHub

Settings > Secrets and variables > Actions > Variables:

| Variable | Value |
|---|---|
| `GCP_WORKLOAD_IDENTITY_PROVIDER` | Full provider name ending in `/providers/sayyara`, from the last command |
| `PLAY_SERVICE_ACCOUNT` | Service account email |
| `PLAY_RELEASE_STATUS` | `draft` while the app has never been rolled out on any track. Delete it afterwards, the default is `completed` |

Without the first two, the workflow still publishes the GitHub release and skips Play with a warning.

### Play Console

1. Users and permissions > the service account > App permissions > add this app and allow "Release apps to testing tracks".
2. The first bundle must be uploaded by hand, signed with the same upload key as the CI secrets (SHA-256 starting `f5bb3281`).

# Deploy the server (browser only, optional)

The app works without the server: sign-in, sync and all offline features run on Firebase directly,
and ARC coach answers from the offline engine. The server (Cloud Functions in `asia-south1`) adds
ARC AI for chat, food photos and theme prompts. Everything below is done in a web browser; no
Firebase CLI, keytool or Android SDK is needed on your PC.

Project ID used everywhere: `YOUR_PROJECT_ID` (in `.firebaserc` and
`.github/workflows/deploy-firebase.yml`; replace it in both if your project ID is different).

## 1. Upgrade to Blaze and set a budget alert

1. Firebase console > your project > gear icon > **Usage and billing** > **Details & settings** >
   **Modify plan** > **Blaze**. Cloud Functions v2 and Secret Manager need Blaze.
2. Google Cloud console > **Billing** > **Budgets & alerts** > **Create budget**. Scope: this
   project. Amount: for example ₹500 per month. Alerts at 50 %, 90 % and 100 % to your email.
   (A budget only alerts; it does not stop spending.)

## 2. Turn on the APIs

Google Cloud console > **APIs & Services** > **Enable APIs and services**, then enable each:
Cloud Functions API, Cloud Run Admin API, Cloud Build API, Artifact Registry API,
Secret Manager API, Firebase Rules API, Cloud Resource Manager API, Eventarc API.

## 3. Create the Groq key secret

1. Get a key at console.groq.com > **API Keys** > **Create API key**.
2. Google Cloud console > **Security** > **Secret Manager** > **Create secret**.
   Name: `GROQ_API_KEY` (exactly). Secret value: the Groq key. Leave the rest as is > **Create**.

The functions read it with `defineSecret("GROQ_API_KEY")`. The key is never in GitHub, the app
or the repository.

## 4. Create the deploy service account

1. Google Cloud console > **IAM & Admin** > **Service accounts** > **Create service account**.
   Name: `github-deploy`. Click **Create and continue**.
2. Grant exactly these roles (type each name in the role box):

| Role | ID | Why |
|---|---|---|
| Cloud Functions Admin | `roles/cloudfunctions.admin` | create and update the functions |
| Cloud Run Admin | `roles/run.admin` | Functions v2 run on Cloud Run |
| Cloud Build Editor | `roles/cloudbuild.builds.editor` | build the function code |
| Artifact Registry Administrator | `roles/artifactregistry.admin` | store builds and set the image clean-up policy |
| Service Account User | `roles/iam.serviceAccountUser` | deploy functions that run as the default compute service account |
| Secret Manager Admin | `roles/secretmanager.admin` | check `GROQ_API_KEY` and give the functions access to it |
| Firebase Rules Admin | `roles/firebaserules.admin` | publish `firestore.rules` |
| Firebase Viewer | `roles/firebase.viewer` | read the Firebase project during deploy |
| Service Usage Consumer | `roles/serviceusage.serviceUsageConsumer` | check that the APIs above are on |

3. Click **Done**.

## 5. Create the JSON key and put it in GitHub

1. Open the `github-deploy` service account > **Keys** > **Add key** > **Create new key** >
   **JSON** > **Create**. A `.json` file downloads.
2. GitHub > your repository > **Settings** > **Secrets and variables** > **Actions** >
   **New repository secret**. Name: `FIREBASE_SERVICE_ACCOUNT`. Value: open the downloaded file in
   Notepad, copy **all** of it and paste. **Add secret**.
3. **Delete the downloaded key file** from your PC (and empty the Recycle Bin). GitHub keeps the
   only copy you need. If it ever leaks: service account > Keys > delete that key, make a new one.

## 6. Run the deploy

GitHub > **Actions** > **Deploy Firebase (functions + Firestore rules)** > **Run workflow**.
It deploys the functions and `firestore.rules` with `--non-interactive --force` (force accepts the
image clean-up policy and removes functions that are no longer in the code), then deletes the
key file from the runner.

## Without deploying (rules only)

If you don't deploy, paste the rules by hand: Firebase console > **Firestore Database** >
**Rules** > replace everything with the contents of `firestore.rules` > **Publish**.

## Troubleshooting

- *Permission denied on build*: in new projects Cloud Build runs as the default compute service
  account (`PROJECT_NUMBER-compute@developer.gserviceaccount.com`). Give it **Cloud Build Service
  Account** (`roles/cloudbuild.builds.builder`) in IAM.
- *Secret not found*: the secret must be named exactly `GROQ_API_KEY` in the same project.
- In the app, "Cloud AI isn't set up yet" means the functions aren't deployed (or not reachable).

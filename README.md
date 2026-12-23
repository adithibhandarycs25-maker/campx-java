# CampX

## Database diagrams

Open `docs/schema.html` in a browser to see the entity relationship diagram and the schema diagram. The file is self-contained.

## Run locally

Requires Node.js 22.13 or newer. From this folder, run:

```powershell
npm.cmd start
```

Open [http://localhost:5000](http://localhost:5000). On first start, CampX creates a SQLite database at `data/campx.sqlite` and stores uploaded listing photos in `uploads/`. No database server or package installation is needed.

Create an account with the **List an item** or **Log in** button. Registration, login and listing use your official `@bmsce.ac.in` email address; other domains are rejected. There is no email verification or OTP step.

Signing up also asks for a recovery question and answer, so a forgotten password can be reset without email. On the login screen choose **Forgot password?**, enter your college email, answer the question and set a new password. Answers are stored as scrypt hashes and compared case-insensitively, and five wrong answers lock that account's reset for 15 minutes. You can change the question at any time from **My requests → Change password**, which is also how accounts created before this feature add one. Payments and deposit settlements are arranged offline between students.

Optional `.env` settings:

```text
PORT=5000
HOST=127.0.0.1
JWT_SECRET=replace-with-a-long-random-secret
CLIENT_ORIGIN=http://127.0.0.1:5500
ADMIN_EMAILS=you@bmsce.ac.in
```

`ADMIN_EMAILS` is a comma-separated list of college addresses that get the **Admin** tab. It adds a moderation screen for open damage reports and disputes, where an admin can resolve a report with a note, hide a listing, or suspend an account (suspended students cannot log in or call the API, and their listings leave the browse grid). The role is stored on the account, so it survives restarts; administrator accounts cannot be suspended from the screen.

`CLIENT_ORIGIN` is only needed when serving the frontend from a separate development origin, such as VS Code Live Server. Keep `HOST` on localhost unless you intend to expose the development server to your network. When running behind a proxy or using the app beyond local development, set a private `JWT_SECRET` and configure HTTPS.

Run the API tests with `npm.cmd test`.

// One-time, run on YOUR computer: node scripts/grant-admin.js you@email.com
// Needs GOOGLE_APPLICATION_CREDENTIALS pointing to a service-account JSON (Firebase console > Project settings > Service accounts). Never commit that file.
const admin = require('firebase-admin');
admin.initializeApp({ credential: admin.credential.applicationDefault() });
(async () => {
  const u = await admin.auth().getUserByEmail(process.argv[2]);
  await admin.auth().setCustomUserClaims(u.uid, { admin: true });
  console.log('Admin role granted to', u.email, '- sign out and in again.');
})();

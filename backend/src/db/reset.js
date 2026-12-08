// Empties every table in DATABASE_URL so a demo starts from a clean server.
// Keeps the schema. Asks for --yes because it deletes all accounts and readings.
//   npm run reset -- --yes
// The in-memory store needs no reset: restarting `npm start` empties it.
require('dotenv').config();
const { Pool } = require('pg');

const TABLES = ['notices', 'issues', 'evidence_anchors', 'temperature_readings', 'sensors', 'users'];

async function main() {
  const url = process.env.DATABASE_URL;
  if (!url) {
    console.error('DATABASE_URL is not set. The in-memory store is emptied by restarting the server.');
    process.exit(1);
  }
  if (!process.argv.includes('--yes')) {
    console.error('This deletes every account, reading, issue and notice on the server. Run again with --yes.');
    process.exit(1);
  }
  const pool = new Pool({ connectionString: url, ssl: url.includes('sslmode=require') ? { rejectUnauthorized: false } : undefined });
  await pool.query(`TRUNCATE ${TABLES.join(', ')} RESTART IDENTITY CASCADE`);
  const { rows } = await pool.query('SELECT (SELECT count(*) FROM users) AS users, (SELECT count(*) FROM temperature_readings) AS readings');
  await pool.end();
  console.log(`Server data cleared: ${rows[0].users} users, ${rows[0].readings} readings left.`);
}

main().catch((e) => { console.error(e); process.exit(1); });

/**
 * QLUVX Trusted Backend API Server (Optional Agora RTC Token & Ledger Helper)
 * Firebase Authentication, Cloud Firestore, and Firebase Storage are the primary backend.
 * ZEGOCLOUD has been completely removed.
 */
const express = require('express');
const cors = require('cors');
const { RtcTokenBuilder, RtcRole } = require('agora-token');
require('dotenv').config();

const app = express();
app.use(cors());
app.use(express.json());

const AGORA_APP_ID = process.env.AGORA_APP_ID || '';
const AGORA_APP_CERTIFICATE = process.env.AGORA_APP_CERTIFICATE || '';
const TOKEN_EXPIRATION_SECONDS = 3600;

app.post('/api/rtc/token', (req, res) => {
  const { channelName, uid, role } = req.body || {};
  if (!channelName || typeof channelName !== 'string') {
    return res.status(400).json({ error: 'channelName is required' });
  }
  if (!AGORA_APP_ID || !AGORA_APP_CERTIFICATE) {
    return res.status(503).json({
      error: 'Server is missing AGORA_APP_ID or AGORA_APP_CERTIFICATE environment variables'
    });
  }
  const numericUid = Number(uid) || 0;
  const rtcRole = role === 'BROADCASTER' ? RtcRole.PUBLISHER : RtcRole.SUBSCRIBER;
  const privilegeExpiredTs = Math.floor(Date.now() / 1000) + TOKEN_EXPIRATION_SECONDS;
  const token = RtcTokenBuilder.buildTokenWithUid(
    AGORA_APP_ID, AGORA_APP_CERTIFICATE, channelName, numericUid, rtcRole, privilegeExpiredTs, privilegeExpiredTs
  );
  return res.json({ token, channelName, uid: numericUid, expiresAt: privilegeExpiredTs });
});

app.get('/api/health', (req, res) => {
  return res.json({ status: 'OK', service: 'QLUVX Backend Server', timestamp: new Date().toISOString() });
});

const PORT = process.env.PORT || 5000;
app.listen(PORT, () => {
  console.log(`QLUVX Backend listening on port ${PORT}`);
});

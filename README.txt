BLOCK PHONE 3.0 - Fabric 1.21.11, client side

  F             take the phone out / put it away
  Left click    unlock, then zoom in
  Esc           zoom out
  H             headphones (audio and calls carry on when the phone is away)
  Camera app    left click photo, R flip, wheel selfie distance, right click back

MESSAGES AND CALLS need a small relay that one person puts online (free Cloudflare account):
  1. Install Node.js from nodejs.org, and make a free account at cloudflare.com.
  2. Double-click relay/DEPLOY.bat and follow the three steps.
  3. Your invite link is the workers.dev address it printed, plus ?key=YOURPASSWORD
     Example: https://blockphone-relay.yourname.workers.dev/?key=longpassword
  4. Everyone pastes that link in the phone's Settings app and presses Enter.
Only share the link with friends: anyone who has it can join, and it does not check names.
Messages and voice pass through your own Cloudflare account and are not end-to-end encrypted.

Needs Fabric Loader 0.18.3+ and Fabric API. The first start downloads Chromium.
The browser is Rinku by Keksuccino (LGPL-2.1-or-later), a fork of MCEF by CinemaMod,
included unmodified: https://github.com/Keksuccino/Rinku

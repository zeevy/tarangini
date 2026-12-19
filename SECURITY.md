# Security

## Report a problem in private

Do not describe a security problem in a public place, such as a public issue, a post or a review.

Report it in private to me: open the [Security tab](https://github.com/zeevy/tarangini/security/advisories/new) of this repo and choose "Report a vulnerability". Only I can read the report.

Please include:

- What the problem is and what an attacker could do with it
- The steps to see it, with the app version, the phone and the Android version
- A stream URL, a file or a small piece of code that shows it, if you have one

## What happens next

| Step | When |
|---|---|
| I confirm that I got the report | Within 7 days |
| I tell you whether I can see the problem and what I plan | Within 21 days |
| I fix it and publish a new version. I name you in the release note if you want it | As soon as the fix is ready |

Please give me the time to ship a fix before you tell anyone else.

## Which versions get fixes

Only the latest released version of the app gets security fixes.

## In scope

- The app code in this repo, including the S3 source in `source/s3`: playback, the library scan, radio stream and playlist parsing, Android Auto, saved settings, the saved S3 key
- The build and release setup in this repo

A problem in a library we use should go to that library first. Tell me too, so that I can update.

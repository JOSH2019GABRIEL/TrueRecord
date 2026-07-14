# RecordIQ License Issuer

Offline tool for generating and signing RecordIQ license files. Has **zero**
dependency on the RecordIQ application or any third-party library - only a
JDK - so it can run on an air-gapped machine that never touches the network.

## 1. Generate a keypair (once, ever)

```bash
./generate-keypair.sh
```

This writes `keys/license-private.pem` and `keys/license-public.pem`.

- **Private key**: keep it only on the machine(s) authorized to issue
  licenses. Never commit it, never send it to a customer.
- **Public key**: copy it into the backend so every deployment can verify
  licenses offline:

  ```bash
  cp keys/license-public.pem ../../backend/src/main/resources/licensing/license-public.pem
  ```

## 2. Issue a license

```bash
javac IssueLicense.java

java IssueLicense \
  --private-key keys/license-private.pem \
  --license-key RIQ-2026-0001 \
  --org-id 3f2a1b10-6e2e-4b8a-9a3d-111111111111 \
  --org-slug unicef-nigeria \
  --tier ENTERPRISE \
  --valid-days 365 \
  --max-users 50 \
  --max-records 5000000 \
  --connectors csv,xlsx \
  --features photo_matching,sso
```

`--org-id` is the organization's UUID (from `GET /api/v1/organizations/current`
once the org has signed up), not its slug - the license is bound to the id.

The tool prints two Base64 blobs: `signedPayloadBase64` and
`signatureBase64`. Send both to the customer; they paste them into
**License → Apply a license** in the RecordIQ app (or `POST /api/v1/license`).

## On-premise licenses

For `--tier ON_PREMISE`, also pass `--machine-fingerprint <value>`, obtained
by asking the customer's deployment for its fingerprint (a future admin
endpoint/CLI will expose `MachineFingerprintService.currentFingerprint()`;
for Phase 1, an ops engineer can call it directly via a debug endpoint or a
one-off Spring Boot test). Set `LICENSE_ENFORCE_FINGERPRINT=true` in that
deployment's environment to activate the check.

## Notes

- All fields except `--private-key`, `--license-key`, `--org-id`,
  `--org-slug`, `--tier`, `--valid-days` are optional; omitted limits mean
  "unlimited".
- Re-running with the same `--license-key` issues a fresh signed file; the
  application stores every license ever applied and always trusts the most
  recently applied ACTIVE one.

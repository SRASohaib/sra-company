# SRA NEXUS Technician Android — Blueprint v2.4 Gap Register
Date: 30 December 2026
Scope: read-only source and CI review of `SRASohaib/sra-company` branch `work/fast-track-technician-android`, plus matching ERP repository assets. This is an implementation register, not a production acceptance certificate.

## 1. Existing implementation evidence

The Android branch currently contains:
- Secure email/password sign-in and password-recovery entry point.
- Multi-business technician profile selection for profiles linked to the signed-in Auth user.
- Assigned-call loading and start/accept workflow.
- Separate, prominent bottom `ADD MY OWN SERVICE CALL` action.
- Self-entered call details including customer, address, phone, appliance, brand, model, serial, fault/remarks, warranty type and OW payment fields.
- Job report submission and work-media upload flow with customer-consent checks.
- Parts custody view, consumed-part reporting and unused-part return.
- Own earnings/settlement ledger view.
- Helpdesk tickets/replies, notifications/read state and call follow-up requests.
- Encrypted pending-action queue with retry on reconnect, app reopen and profile selection.
- Permission checks that fail closed when permission lookup fails.

Evidence reviewed: `TechnicianSecureActivity.java` (1,726 lines) and `SupabaseTechnicianApi.java` (805 lines) on the branch listed above.

## 2. CI evidence

For commit `91a49d3ce2a181558cef4bee90c71f79b3691199`:
- Technician Android Source Compile Check: success (run 52773670754).
- Technician Android Device Tests: success (run 52773670694).

These results establish the checks in those workflows passed; they do not establish real-device, production-backend, or full blueprint acceptance.

## 3. Blueprint v2.4 requirements not yet evidenced in the Android implementation

### P0 — complete before calling the Technician App feature-complete
1. **Native navigation / information architecture:** current screen exposes several actions as vertically stacked controls; the only explicitly large bottom action is ADD MY OWN SERVICE CALL. Review and implement a coherent mobile navigation structure without moving or hiding that required prominent action. Keep permissions reflected in navigation and direct-action authorization.
2. **Full assigned-job lifecycle parity:** prove schedule, check-in, inspection/diagnosis, estimate/customer approval, progress, parts request, proof, customer confirmation, revisit, cancellation, closure and Admin verification against backend state transitions.
3. **Rate-card and payout correctness:** prove technician-specific effective rate selection, immutable applied rate version, prospective rate changes and no client ability to edit rate.
4. **Repeat-call policy:** prove three-month serial-number OR phone matching, different-appliance/shared-family-phone safeguards, review/deduction handling and reasoned audited Admin exceptions.
5. **Parts custody reconciliation:** prove issued/consumed/unused-return/warranty-return/damaged/lost/adjustment movements with part-wise quantity and rupee values, concurrency safety and Admin ledger reconciliation.
6. **OW collection and settlement:** prove positive amount/payment-method validation, transaction reference/evidence, verified collection, technician remittance, payout, advances, deductions and pending/paid reconciliation with double-entry accounting.
7. **Offline safety:** prove every supported queued action preserves ordering, tenant/profile binding, idempotency and retry visibility; test expired/revoked sessions and permanent validation failures so the queue cannot silently loop or duplicate money/stock/job movements.
8. **Android release/device acceptance:** physical-device tests for camera/media permissions, low/no network, reconnect, session revoke, app update, device loss and full job workflow.

### P1 — v2.4 technician growth and customer-service extensions
9. **Technician public mini-profile:** approved profile/photo, skills, appliance categories, brands handled, service areas, availability, business affiliation, verified credentials, genuine feedback and booking action, all subject to tenant/Super Admin enablement.
10. **Evidence-backed technician metrics:** verified job counts, repeat-customer rate, response-time distribution, warranty/complaint resolution and last verified activity; definitions, time window, denominator, sample size and refresh timestamp must be visible/traceable.
11. **Technician metric dispute/correction:** technician can view and dispute inaccurate metrics; Admin corrections require reason and audit. Cancelled, duplicate, test, unverified self-entered and fraudulent jobs must not inflate positive metrics.
12. **Technician referrals:** optional unique referral link, QR card and shareable creative; source/campaign/time/consent attribution and anti-fraud/attribution-window handling.
13. **Digital Service & Warranty Card:** generated only after eligible verified completion; correct job/appliance/work/parts/service date/repair-warranty/next-service/business/technician details; safe delivery and retry.
14. **QR and privacy:** public QR shows only approved profile and safe booking route; private appliance/service card requires authentication or purpose-limited grant; revocable, non-enumerable links.
15. **Customer reminders integration:** opt-in/out, channel preferences, quiet hours, approved templates, rate limits, suppression and idempotent delivery where technician-created card/service follow-up triggers messaging.

## 4. Cross-system requirements
- Super Admin must provision, reset, disable and control technician credentials and technician/module/action entitlements; Business Admin may delegate only within Super Admin ceilings.
- Tenant isolation must be enforced by API authorization and database RLS, not UI hiding alone.
- Technician cannot view other technicians' private records, earnings or customer data.
- Customer identity, customer consent, work-media access and service-card sharing remain purpose-limited.
- All important financial, permission, profile, metric, referral, media and service actions require auditable events.
- No identifiable customer appliance/service data may be sold or sent to ad targeting.

## 5. Next implementation order
1. Complete a screen-to-blueprint and RPC-to-blueprint traceability map for the existing Android source.
2. Close P0 assigned-job lifecycle, payout, repeat-call, parts and OW reconciliation gaps with isolated PostgreSQL tests.
3. Build/validate v2.4 profile, metric-dispute, referral and digital-card backend contracts before adding Android UI that depends on them.
4. Add Android UI/API integration and tests for each accepted contract.
5. Run physical-device and multi-tenant negative tests.
6. Obtain explicit approval before merging, production migration or production deployment.

## 6. Safety boundary
All work remains on development/feature branches and isolated synthetic-data tests. No production database migration, production deployment, paid upgrade, or PR merge is authorized by this register.

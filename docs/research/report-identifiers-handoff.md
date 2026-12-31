# Report identifiers for the backend owner

The owner asked for a customer-facing request number distinct from the admin’s internal report identifier. The app currently stores the ticket returned by submit_report and sends that same ticket to report_status. Email replies are still disabled.

## Proposed contract

- Return a stable customer request ID in submit_report. Label it “Customer request ID” in the app and email.
- Keep the internal report ID for admin operations. Admin staff need a way to find the matching report using the customer request ID.
- Accept the customer request ID in report_status and return only the status and due time intended for the reporter.
- Define how repeated reports from the same network relate to the customer ID, the internal report, and any notification address.
- Preserve status lookup for existing ticket numbers during migration. Define the lifetime and expiry of old and new identifiers.
- Confirm how email content, delivery and retention interact with the request ID before the app offers email replies.

The proposed change needs the database and admin owners to agree the endpoint shape and migration. The mobile app should not invent a second number that the backend cannot resolve.

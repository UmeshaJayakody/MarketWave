# 0008. No custom JavaScript on dealer sites

- Status: Accepted
- Date: 2026-05-19

## Context

The original design stored `custom_js` per store. Dealer sites run on subdomains of the platform domain; arbitrary
dealer scripts could steal visitors' data, phish with the platform's reputation, or attack the parent domain's
cookies. That is stored XSS by design.

## Decision

No arbitrary JavaScript. Dealers configure whitelisted integrations (Google Analytics ID, Meta Pixel ID, WhatsApp chat
button) that the platform renders itself. Custom CSS is allowed but sanitized and scoped to the site root.
Site documents are validated against a schema per block type, and rich text is sanitized on the server.

## Consequences

- Dealers cannot add arbitrary widgets; popular ones become first-class integrations or blocks.
- The platform can promise visitors a safe experience on every dealer site.

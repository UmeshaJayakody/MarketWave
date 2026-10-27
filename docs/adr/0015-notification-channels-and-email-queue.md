# 0015. Notifications: channels chosen per category, email through a queue

- Status: Accepted
- Date: 2026-07-05

## Context

Sellers need to hear that their ad is live, needs changes, expired or was taken down. Buyers need
alerts for new matches on their saved searches, and an email when a message arrives while they are
away. People want to choose what reaches them where, a burst of matches must not become a burst of
emails, and nothing should depend on the mail server being up at the moment something happens.

## Decision

- **notification-service only consumes events** (identity, listing, search, chat) through idempotent
  consumers. No service calls it, and it calls no service. Everything it shows or sends comes from the
  event, or from its own copy of what it needs to reach people (`recipients`, kept current from
  identity events).
- **Categories and channels.** Every notification has a category (account, your ads, saved searches,
  messages). People choose in-app and email per category, and each category says which channels may
  be changed. Account news is in the app only; message alerts are email only, because chat has its own
  unread badge. Only changed choices are stored; everything else uses the category's default.
- **Channels are strategies.** The notifier offers each request to every `NotificationChannel`
  (in-app, email), and each decides from the person's preferences. Push or SMS would be one more class.
- **Email goes through a queue in the same database.** The email channel writes an `email_queue` row in
  the transaction that consumed the event, next to the notification and its outbox event. A scheduled
  sender, leader-elected with ShedLock so only one instance sends, delivers due rows. It never holds
  a transaction while talking to SMTP, and retries failures after 1, 4, 9 and 16 minutes before giving
  up. Whether someone may be emailed (confirmed address, active account) is checked at send time.
- **Batching and throttling.** Saved-search alerts are digest emails: they wait 15 minutes, and
  everything pending for that person goes out in one email. Message emails are skipped if the
  recipient had the app open when the message arrived, and limited to one per conversation per
  30 minutes.
- **Old news is not news.** Consumers start from the beginning of each topic, so state can be rebuilt
  by replay. Events older than 48 hours still update state but notify nobody, so a replay or a long
  outage does not email people about last month.
- **Live badges through the hub.** Each in-app notification also publishes `NotificationCreated`;
  chat-service's WebSocket hub pushes it to the person's open tabs ([ADR 0014](0014-websocket-hub-with-redis-fan-out.md)).

## Consequences

- Emails are at least once: a crash between sending and recording the outcome sends that email
  again. Duplicate notifications are prevented by the inbox and a unique `(source_event_id, user_id)`.
- Adding a kind of notification is one method in `ActivityNotifications` and one case in a consumer.
- Producers had to say why things happened (listing's `ListingPublished.cause`, `ListingRemoved.byModerator`),
  so the notifier can tell an approval from a seller resuming their own ad. Those fields were added
  without breaking existing consumers.
- Security emails (verification, password reset) stay in identity-service: they must go out even if
  the notification pipeline is behind.

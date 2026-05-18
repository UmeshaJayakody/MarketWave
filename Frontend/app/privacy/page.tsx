import type { Metadata } from 'next';

export const metadata: Metadata = { title: 'Privacy Policy' };

const sections = [
  {
    title: '1. Information We Collect',
    items: [
      { sub: 'Account Information', text: 'Name, email address, phone number, country, and password (stored as a secure hash) when you register.' },
      { sub: 'Listing Data', text: 'Vehicle details, images, pricing, and location information you provide when creating advertisements.' },
      { sub: 'Usage Data', text: 'Pages visited, search queries, filters used, listings viewed, and interactions with features such as likes, chats, and bids.' },
      { sub: 'Device & Technical Data', text: 'IP address, browser type and version, operating system, referral URLs, and session identifiers.' },
      { sub: 'Payment Data', text: 'Transaction metadata and payment status. Full card details are never stored by MarketWave — they are handled directly by our PCI-compliant payment processor.' },
      { sub: 'Communications', text: 'Messages sent through our chat and preorder messaging system for platform safety and dispute resolution.' },
    ],
  },
  {
    title: '2. How We Use Your Information',
    items: [
      { sub: 'Platform Operation', text: 'To create and manage your account, display your listings, process payments, and facilitate communications.' },
      { sub: 'Personalization', text: 'To provide AI-powered vehicle recommendations, targeted search results, and relevant notifications.' },
      { sub: 'Safety & Fraud Prevention', text: 'To detect, investigate, and prevent fraudulent transactions and platform abuse.' },
      { sub: 'Communications', text: 'To send transactional emails (account, listing, bid updates) and, where you have opted in, marketing communications.' },
      { sub: 'Analytics & Improvement', text: 'To understand platform usage patterns and improve features, performance, and user experience.' },
      { sub: 'Legal Compliance', text: 'To comply with applicable laws, respond to legal requests, and enforce our Terms of Service.' },
    ],
  },
  {
    title: '3. Information Sharing',
    items: [
      { sub: 'Public Listings', text: 'Vehicle advertisements and store profiles you publish are visible to all platform visitors.' },
      { sub: 'Buyer-Seller Contact', text: 'When a buyer initiates contact, your username and response are shared within the conversation.' },
      { sub: 'Service Providers', text: 'We share data with vetted third parties providing cloud hosting, email delivery, payment processing, and analytics — bound by strict data processing agreements.' },
      { sub: 'Legal Requirements', text: 'We may disclose information when required by law, court order, or to protect the rights and safety of MarketWave, users, or the public.' },
      { sub: 'Business Transfers', text: 'In the event of a merger or acquisition, user data may be transferred as a business asset with equivalent privacy protections.' },
    ],
  },
  {
    title: '4. Data Retention',
    items: [
      { sub: 'Active Accounts', text: 'We retain your data for as long as your account is active or as needed to provide services.' },
      { sub: 'Deleted Accounts', text: 'Upon account deletion, personally identifiable information is removed within 30 days, except where retention is required for legal, financial, or safety reasons.' },
      { sub: 'Transaction Records', text: 'Payment and transaction records are retained for 7 years to comply with financial regulations.' },
    ],
  },
  {
    title: '5. Your Rights',
    items: [
      { sub: 'Access & Portability', text: 'You may request a copy of the personal data we hold about you in a machine-readable format.' },
      { sub: 'Correction', text: 'You may update inaccurate or incomplete personal information through your account settings at any time.' },
      { sub: 'Deletion', text: 'You may request deletion of your account and associated personal data, subject to legal retention obligations.' },
      { sub: 'Opt-Out', text: 'You may opt out of marketing emails via the unsubscribe link in any such communication or through your notification settings.' },
      { sub: 'Withdraw Consent', text: 'Where processing is based on consent, you may withdraw it at any time without affecting the lawfulness of prior processing.' },
    ],
  },
  {
    title: '6. Security',
    items: [
      { sub: 'Technical Measures', text: 'We use industry-standard encryption (TLS 1.3), hashed passwords (bcrypt), access controls, and regular security audits.' },
      { sub: 'Incident Response', text: 'In the event of a data breach affecting your personal data, we will notify you and relevant authorities as required by applicable law.' },
    ],
  },
  {
    title: '7. Cookies',
    items: [
      { sub: 'Essential Cookies', text: 'Required for authentication, session management, and core platform functionality. Cannot be disabled.' },
      { sub: 'Analytics Cookies', text: 'Help us understand how visitors use the platform. You may opt out via your browser settings or our cookie preference center.' },
    ],
  },
  {
    title: '8. International Transfers',
    items: [
      { sub: 'Cross-Border Data', text: 'Your data may be processed in countries other than your own. Where this occurs, we ensure adequate safeguards are in place, such as standard contractual clauses.' },
    ],
  },
];

export default function PrivacyPage() {
  return (
    <div className="container py-16">
      <div className="max-w-3xl mx-auto">
        <div className="mb-10">
          <h1 className="heading-display mb-3">Privacy Policy</h1>
          <p className="text-sm text-[#9ca3af]">Last updated: 1 January 2025</p>
        </div>

        <div className="glass-card p-8 mb-6">
          <p className="text-[#6b7280] leading-relaxed">
            MarketWave is committed to protecting your privacy. This Policy explains what personal
            information we collect, how we use it, and the rights available to you. It applies to
            all users of the MarketWave platform, including buyers, sellers, dealers, and visitors.
          </p>
        </div>

        <div className="space-y-6">
          {sections.map((s) => (
            <div key={s.title} className="glass-card p-6">
              <h2 className="text-base font-semibold text-[#0f172a] mb-4">{s.title}</h2>
              <div className="space-y-3">
                {s.items.map((item) => (
                  <div key={item.sub}>
                    <p className="text-sm font-medium text-[#374151] mb-0.5">{item.sub}</p>
                    <p className="text-sm text-[#6b7280] leading-relaxed">{item.text}</p>
                  </div>
                ))}
              </div>
            </div>
          ))}
        </div>

        <div className="glass-card p-6 mt-6">
          <h2 className="text-base font-semibold text-[#0f172a] mb-3">9. Contact Us</h2>
          <p className="text-sm text-[#6b7280] leading-relaxed mb-2">
            For privacy-related questions, requests, or concerns, please contact our Data Protection team:
          </p>
          <a href="mailto:privacy@marketwave.com" className="text-sm text-[#1a56db] font-medium hover:underline">
            privacy@marketwave.com
          </a>
          <p className="text-sm text-[#9ca3af] mt-1">MarketWave, Colombo 03, Sri Lanka</p>
        </div>
      </div>
    </div>
  );
}

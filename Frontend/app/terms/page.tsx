import type { Metadata } from 'next';

export const metadata: Metadata = { title: 'Terms of Service' };

const sections = [
  {
    title: '1. Acceptance of Terms',
    body: 'By accessing or using MarketWave ("the Platform"), you agree to be bound by these Terms of Service and all applicable laws. If you do not agree, you must not use the Platform. We reserve the right to update these terms at any time; continued use constitutes acceptance of the revised terms.',
  },
  {
    title: '2. Eligibility',
    body: 'You must be at least 18 years old and legally capable of entering binding contracts in your jurisdiction to create an account or post listings. By registering, you represent and warrant that all information you provide is accurate and complete.',
  },
  {
    title: '3. User Accounts',
    body: 'You are responsible for maintaining the confidentiality of your account credentials. You agree to notify us immediately of any unauthorized use of your account. MarketWave is not liable for losses resulting from unauthorized account access caused by your failure to safeguard your credentials.',
  },
  {
    title: '4. Listings and Content',
    body: 'Sellers are solely responsible for the accuracy and legality of their listings. You warrant that you have the right to sell the vehicle described, that descriptions are truthful and not misleading, that the vehicle is free of undisclosed encumbrances, and that images and media are your own or properly licensed. MarketWave reserves the right to remove any listing at its discretion.',
  },
  {
    title: '5. Prohibited Activities',
    body: 'You may not: post fraudulent, stolen, or misrepresented vehicles; use the platform for money laundering or illegal activities; scrape, crawl, or harvest data without express written permission; attempt to circumvent security measures; post spam, unsolicited communications, or advertisements outside designated areas; or impersonate any person or entity.',
  },
  {
    title: '6. Transactions and Payments',
    body: 'MarketWave acts as a marketplace intermediary and is not a party to transactions between buyers and sellers. All payment processing is handled by third-party payment providers. Listing fees and subscription charges are non-refundable unless otherwise specified in our Refund Policy.',
  },
  {
    title: '7. Preorders and Bidding',
    body: 'Preorder commitments and auction bids are binding on the buyer once accepted or won. Failure to complete a transaction may result in account suspension and forfeit of any deposit. MarketWave reserves the right to cancel any auction or preorder for legitimate operational reasons.',
  },
  {
    title: '8. Intellectual Property',
    body: 'All platform content, trademarks, and technology are owned by MarketWave or its licensors. You grant MarketWave a non-exclusive, royalty-free license to display and promote content you upload for the purpose of operating the Platform. You retain ownership of your original content.',
  },
  {
    title: '9. Limitation of Liability',
    body: 'To the maximum extent permitted by law, MarketWave shall not be liable for indirect, incidental, consequential, or punitive damages arising from your use of the Platform. Our total aggregate liability shall not exceed the amounts you paid us in the 12 months preceding the claim.',
  },
  {
    title: '10. Indemnification',
    body: 'You agree to indemnify, defend, and hold harmless MarketWave and its officers, directors, employees, and agents from any claims, damages, or expenses arising from your use of the Platform, your listings, your transactions, or your violation of these Terms.',
  },
  {
    title: '11. Governing Law',
    body: 'These Terms are governed by the laws of Sri Lanka. Any disputes shall be subject to the exclusive jurisdiction of the courts of Colombo, Sri Lanka, unless otherwise required by applicable consumer protection law in your jurisdiction.',
  },
  {
    title: '12. Contact',
    body: 'For questions about these Terms, please contact us at legal@marketwave.com or write to MarketWave, Colombo 03, Sri Lanka.',
  },
];

export default function TermsPage() {
  return (
    <div className="container py-16">
      <div className="max-w-3xl mx-auto">
        <div className="mb-10">
          <h1 className="heading-display mb-3">Terms of Service</h1>
          <p className="text-sm text-[#9ca3af]">Last updated: 1 January 2025</p>
        </div>

        <div className="glass-card p-8 mb-6">
          <p className="text-[#6b7280] leading-relaxed">
            These Terms of Service govern your access to and use of the MarketWave vehicle marketplace
            platform. Please read them carefully before creating an account or posting a listing.
          </p>
        </div>

        <div className="space-y-6">
          {sections.map((s) => (
            <div key={s.title} className="glass-card p-6">
              <h2 className="text-base font-semibold text-[#0f172a] mb-3">{s.title}</h2>
              <p className="text-sm text-[#6b7280] leading-relaxed">{s.body}</p>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}

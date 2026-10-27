import type { Metadata } from "next";
import Link from "next/link";
import { LegalPage, type LegalSection } from "@/components/legal/legal-page";
import { SITE_INFO } from "@/lib/site-info";

export const metadata: Metadata = {
  title: "Privacy policy",
  description: "What MarketWave collects, why, who sees it, and the choices you have.",
};

// To be reviewed by a lawyer before launch; keep the text in step with what the services store.
const SECTIONS: LegalSection[] = [
  {
    id: "summary",
    title: "In short",
    body: (
      <ul>
        <li>We collect what you give us to buy and sell vehicles, and a little about how MarketWave is used.</li>
        <li>Ads are public. Your email and, unless you choose to show it, your phone number are not.</li>
        <li>We do not sell your personal information.</li>
      </ul>
    ),
  },
  {
    id: "collect",
    title: "What we collect",
    body: (
      <ul>
        <li><strong>Your account:</strong> name, email, country and city, and your phone number if you add one. Passwords are stored only as a secure hash. If you sign in with Google, we receive your name and email from Google.</li>
        <li><strong>Your ads and stores:</strong> vehicle details, photos, the price, the area the vehicle is in, and the contact details you choose to show. For dealers, the store profile and website.</li>
        <li><strong>What you do on MarketWave:</strong> chat messages, bids, reservations (with the phone number you give the seller), wanted requests, vehicles in My Garage, saved ads and saved searches.</li>
        <li><strong>Payments:</strong> the amount, what it was for and whether it succeeded. Card details go to PayHere, never to us.</li>
        <li><strong>Technical details:</strong> the browser and device you sign in from (so you can see and end your sessions), and logs we use to keep the service running and secure.</li>
      </ul>
    ),
  },
  {
    id: "use",
    title: "How we use it",
    body: (
      <ul>
        <li>To run your account, publish your ads and connect you with buyers and sellers.</li>
        <li>To check ads before they go live and to look into reports of scams or abuse.</li>
        <li>To send the emails you need (confirming your email, resetting a password) and the alerts and notifications you choose.</li>
        <li>To show price guidance: asking prices of ads (make, model, year and price, without your details) become part of each model&apos;s price history.</li>
        <li>To improve search and fix problems.</li>
      </ul>
    ),
  },
  {
    id: "ai",
    title: "Automated tools",
    body: (
      <p>
        Some features use AI models: reading a search typed as a sentence, suggesting an ad description, matching ads to
        wanted requests, and checking new ads for signs of scams. They see the text of the search or ad, not your account
        details. The scam check can only send an ad to a person for review; it never rejects an ad on its own.
      </p>
    ),
  },
  {
    id: "sharing",
    title: "Who sees what",
    body: (
      <ul>
        <li><strong>Everyone</strong> (including search engines) sees live ads: the vehicle, photos, price, area, the seller&apos;s name or store, and a phone number only if you chose to show it.</li>
        <li><strong>The other person in a chat or reservation</strong> sees the messages and details you send them.</li>
        <li><strong>Service providers</strong> that run parts of MarketWave for us (hosting, email, payments, AI models) process data only to provide that service.</li>
        <li><strong>Authorities</strong>, when the law requires it, or to protect users from fraud.</li>
      </ul>
    ),
  },
  {
    id: "cookies",
    title: "Cookies and storage",
    body: (
      <p>
        We use one cookie to keep you signed in, and your browser&apos;s storage for preferences such as light or dark mode. We
        do not use advertising cookies.
      </p>
    ),
  },
  {
    id: "keep",
    title: "How long we keep it",
    body: (
      <p>
        We keep your information while your account is open. Ads you remove stop being shown at once; we keep a record of
        them for a while to handle disputes and fraud reports. Price history keeps only the vehicle details and price.
      </p>
    ),
  },
  {
    id: "choices",
    title: "Your choices",
    body: (
      <ul>
        <li>Edit your profile and choose which emails and notifications you get in <Link href="/account" className="font-medium text-primary hover:underline">your account</Link>.</li>
        <li>Pause, mark as sold or delete your ads at any time.</li>
        <li>See and sign out of the devices signed in to your account.</li>
        <li>Ask us for a copy of your information, to correct it, or to close your account and delete it.</li>
      </ul>
    ),
  },
  {
    id: "security",
    title: "Keeping it safe",
    body: (
      <p>
        Connections are encrypted, passwords are hashed, and sign-in sessions can be ended from your account. Staff see
        personal information only when their work needs it. MarketWave is not meant for anyone under 18.
      </p>
    ),
  },
  {
    id: "contact",
    title: "Changes and contact",
    body: (
      <>
        <p>We may update this policy as MarketWave changes; the date at the top shows when it last changed.</p>
        <p>
          For anything about your information, email <a href={`mailto:${SITE_INFO.supportEmail}`} className="font-medium text-primary hover:underline">{SITE_INFO.supportEmail}</a> or
          use the <Link href="/contact" className="font-medium text-primary hover:underline">contact page</Link>.
        </p>
      </>
    ),
  },
];

export default function PrivacyPage() {
  return (
    <LegalPage title="Privacy policy" updated="5 September 2026" sections={SECTIONS}
      description="What MarketWave collects, why we need it, who sees it, and the choices you have." />
  );
}

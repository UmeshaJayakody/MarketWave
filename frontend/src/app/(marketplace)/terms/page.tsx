import type { Metadata } from "next";
import Link from "next/link";
import { LegalPage, type LegalSection } from "@/components/legal/legal-page";
import { SITE_INFO } from "@/lib/site-info";

export const metadata: Metadata = {
  title: "Terms of service",
  description: "The rules for using MarketWave: accounts, ads, dealer websites, paid ad slots, auctions and reservations.",
};

// To be reviewed by a lawyer before launch; keep the text in step with how the product works.
const SECTIONS: LegalSection[] = [
  {
    id: "about",
    title: "About these terms",
    body: (
      <>
        <p>
          MarketWave is an online marketplace where people and dealers in Sri Lanka list vehicles for sale, and buyers find
          them. These terms apply whenever you use MarketWave, including dealer websites on marketwave.lk addresses. By
          creating an account or posting an ad you agree to them.
        </p>
        <p>
          MarketWave brings buyers and sellers together. <strong>We are not a party to any sale</strong>: the vehicle, its
          condition, its papers and the payment are between the buyer and the seller.
        </p>
      </>
    ),
  },
  {
    id: "accounts",
    title: "Your account",
    body: (
      <ul>
        <li>Give your real name and an email address you use. We ask you to confirm it before you can post ads, bid or reserve.</li>
        <li>Keep your password to yourself. You are responsible for what is done with your account.</li>
        <li>One person, one account. Dealers add their staff to their store instead of sharing a login.</li>
        <li>You can sign out of other devices at any time from your account&apos;s security page.</li>
      </ul>
    ),
  },
  {
    id: "ads",
    title: "Posting ads",
    body: (
      <>
        <ul>
          <li>Only list vehicles you own or are authorised to sell, and describe them honestly: year, mileage, condition, accidents and repairs.</li>
          <li>Photos must be of the vehicle in the ad and taken or owned by you.</li>
          <li>Prices are asking prices in the currency shown. Say if a price is negotiable.</li>
          <li>Keep phone numbers, emails and links out of the title and description; use the contact settings, so buyers can reach you safely.</li>
          <li>Mark an ad as sold, or remove it, once the vehicle is no longer for sale.</li>
        </ul>
        <p>
          Every ad is checked before it goes live, automatically and, for new sellers and anything flagged, by our team. We may
          ask you to change an ad, decline it, or remove it later if it breaks these terms.
        </p>
      </>
    ),
  },
  {
    id: "not-allowed",
    title: "What isn't allowed",
    body: (
      <ul>
        <li>Stolen vehicles, vehicles without valid documents, or tampered chassis or engine numbers.</li>
        <li>Asking for advance payments or deposits for a vehicle the buyer has not seen.</li>
        <li>Fake, duplicate or misleading ads, and prices meant to bait buyers.</li>
        <li>Harassment, spam or offensive content in ads, chats or reviews.</li>
        <li>Collecting other users&apos; details, or using MarketWave&apos;s data or pages in bulk by automated means.</li>
      </ul>
    ),
  },
  {
    id: "buying",
    title: "Buying safely",
    body: (
      <p>
        Inspect the vehicle and its papers in person before you pay, check that the chassis number matches the registration,
        and complete the transfer of ownership with the Department of Motor Traffic. Price guidance on MarketWave (price
        checks, price history, garage estimates) is based on asking prices of similar ads and is a guide only, not a
        valuation. See <Link href="/guides" className="font-medium text-primary hover:underline">our safety guides</Link>.
      </p>
    ),
  },
  {
    id: "payments",
    title: "Ad slots and payments",
    body: (
      <>
        <p>
          Each seller gets free ads every month in every category. Further ads need a paid ad slot, bought one at a time or in
          packs. Current prices are on the <Link href="/pricing" className="font-medium text-primary hover:underline">pricing page</Link>.
        </p>
        <ul>
          <li>Payments are made through PayHere. MarketWave does not see or store your card details.</li>
          <li>Bought slots stay on your account for that category until you use them.</li>
          <li>A slot is used when an ad goes live. If an ad is declined, or you withdraw it before it goes live, its slot goes back to your account.</li>
        </ul>
      </>
    ),
  },
  {
    id: "dealer-websites",
    title: "Dealer stores and websites",
    body: (
      <ul>
        <li>A store owner is responsible for the store&apos;s website, its content and the staff they add to it.</li>
        <li>Your website shows your live ads automatically. Its text, images and blog posts must follow these terms.</li>
        <li>We may suspend a store, and its website, that breaks these terms or misleads buyers.</li>
      </ul>
    ),
  },
  {
    id: "auctions",
    title: "Auctions and reservations",
    body: (
      <>
        <p>
          A seller can auction a live ad. Bids are offers to buy at that price; a bid in the last two minutes extends the
          auction so others can answer. If the reserve price is met, the highest bidder and the seller are expected to
          complete the sale in good faith, after the buyer has inspected the vehicle.
        </p>
        <p>
          Sellers can also take reservations for incoming stock. A reservation tells the seller you are interested and how to
          reach you; it is not a payment, and either side can cancel it.
        </p>
      </>
    ),
  },
  {
    id: "content",
    title: "Your content",
    body: (
      <p>
        You keep the rights to what you post. You allow MarketWave to show, store, resize and share it in the marketplace,
        on your dealer website, in search engines and in our own promotion of your ads, for as long as it is on MarketWave.
      </p>
    ),
  },
  {
    id: "suspension",
    title: "Suspending accounts",
    body: (
      <p>
        We may limit, suspend or close an account that breaks these terms, puts other users at risk, or is used for fraud. Where
        we can, we tell you why and give you a chance to put it right.
      </p>
    ),
  },
  {
    id: "liability",
    title: "Our responsibility",
    body: (
      <p>
        We work to keep MarketWave available, accurate and safe, but we cannot guarantee that every ad is accurate or that
        the service is never interrupted. To the extent the law allows, MarketWave is not liable for losses arising from a
        sale between users, or from relying on price guidance. Nothing in these terms limits rights you have under Sri Lankan
        consumer law.
      </p>
    ),
  },
  {
    id: "changes",
    title: "Changes and contact",
    body: (
      <>
        <p>
          We may update these terms as MarketWave changes; the date at the top shows when they last changed. These terms are
          governed by the laws of Sri Lanka.
        </p>
        <p>
          Questions? Email <a href={`mailto:${SITE_INFO.supportEmail}`} className="font-medium text-primary hover:underline">{SITE_INFO.supportEmail}</a> or
          use the <Link href="/contact" className="font-medium text-primary hover:underline">contact page</Link>.
        </p>
      </>
    ),
  },
];

export default function TermsPage() {
  return (
    <LegalPage title="Terms of service" updated="5 September 2026" sections={SECTIONS}
      description="The rules for using MarketWave, in plain words: accounts, ads, dealer websites, paid ad slots, auctions and reservations." />
  );
}

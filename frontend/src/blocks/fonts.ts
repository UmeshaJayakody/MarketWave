import { Hanken_Grotesk, Inter, Montserrat, Playfair_Display, Poppins } from "next/font/google";

/**
 * The fonts a dealer theme can choose. Each sets a CSS variable that the theme points the
 * site's sans-serif font at (see lib/sites/theme.ts). Not preloaded: a site uses one of them.
 * Hanken Grotesk is the MarketWave template's font, the same as the marketplace's.
 */
const hanken = Hanken_Grotesk({ subsets: ["latin"], variable: "--font-site-hanken", preload: false });
const inter = Inter({ subsets: ["latin"], variable: "--font-site-inter", preload: false });
const poppins = Poppins({ subsets: ["latin"], weight: ["400", "500", "600", "700"], variable: "--font-site-poppins", preload: false });
const montserrat = Montserrat({ subsets: ["latin"], variable: "--font-site-montserrat", preload: false });
const playfair = Playfair_Display({ subsets: ["latin"], variable: "--font-site-playfair", preload: false });

export const siteFontVariables = [hanken.variable, inter.variable, poppins.variable, montserrat.variable, playfair.variable].join(" ");

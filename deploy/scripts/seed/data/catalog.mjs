// The demo marketplace: who is on it, what they sell, and what buyers are looking for.
// Taxonomy ids are listing-service's (V2__taxonomy_seed.sql, V5__taxonomy_additions.sql).

export const PASSWORD = "Seed-Drive-2026";

export const CATEGORY = { cars: 1, suvs: 2, vans: 3, pickups: 4, motorcycles: 5, threeWheelers: 6, lorries: 7, buses: 8 };

/** Free ads per seller, per category, per month (commerce-service V2__pricing_seed.sql). */
export const FREE_ADS = { 1: 3, 2: 3, 3: 3, 4: 3, 5: 5, 6: 5, 7: 2, 8: 2 };

/**
 * The vehicles, one per photo set. Prices are LKR for the newest and oldest year (straight
 * line in between, then ±6%), always above the moderation floors.
 */
export const MODELS = {
  mustang: {
    name: "Ford Mustang", brandId: 29, brand: "ford", modelId: 187, model: "mustang", categoryId: CATEGORY.cars, bodyTypeId: 4,
    fuel: "PETROL", transmission: "AUTOMATIC", engineCc: 4951, years: [2016, 2021], price: [19_500_000, 33_000_000],
    trims: ["GT 5.0", "GT Premium", "EcoBoost Premium"], colours: ["Shadow Black", "Magnetic Grey", "Race Red"],
    features: ["AIR_CONDITIONING", "ABS", "AIRBAGS", "REVERSE_CAMERA", "CRUISE_CONTROL", "KEYLESS_ENTRY", "PUSH_START", "LEATHER_SEATS", "ALLOY_WHEELS"],
    blurb: "V8 coupe with the active exhaust, Recaro seats and the digital cluster. Never tracked.",
  },
  thar: {
    name: "Mahindra Thar", brandId: 13, brand: "mahindra", modelId: 188, model: "thar", categoryId: CATEGORY.suvs, bodyTypeId: 6,
    fuel: "DIESEL", transmission: "MANUAL", engineCc: 2184, years: [2021, 2024], price: [9_400_000, 13_900_000],
    trims: ["LX 4x4", "LX Hard Top", "AX Opt"], colours: ["Stealth Black", "Galaxy Grey", "Napoli Black"],
    features: ["AIR_CONDITIONING", "POWER_STEERING", "ABS", "AIRBAGS", "FOUR_WHEEL_DRIVE", "ALLOY_WHEELS", "BLUETOOTH"],
    blurb: "Hard top 4x4 with the low-range transfer case, roof rack and LED light bar.",
  },
  gclass: {
    name: "Mercedes-Benz G-Class", brandId: 21, brand: "mercedes-benz", modelId: 189, model: "g-class", categoryId: CATEGORY.suvs, bodyTypeId: 6,
    fuel: "PETROL", transmission: "AUTOMATIC", engineCc: 3982, years: [2019, 2023], price: [92_000_000, 148_000_000],
    trims: ["G 63 AMG", "G 500", "G 63 Night Package"], colours: ["Obsidian Black", "Night Black Magno"],
    features: ["AIR_CONDITIONING", "ABS", "AIRBAGS", "REVERSE_CAMERA", "PARKING_SENSORS", "CRUISE_CONTROL", "KEYLESS_ENTRY", "PUSH_START", "NAVIGATION", "SUNROOF", "LEATHER_SEATS", "FOUR_WHEEL_DRIVE", "TURBO"],
    blurb: "Agent-maintained, three differential locks, Burmester sound and the AMG ride control.",
  },
  sprinter: {
    name: "Mercedes-Benz Sprinter", brandId: 21, brand: "mercedes-benz", modelId: 190, model: "sprinter", categoryId: CATEGORY.vans, bodyTypeId: 8,
    fuel: "DIESEL", transmission: "AUTOMATIC", engineCc: 2143, years: [2017, 2022], price: [17_800_000, 31_500_000],
    trims: ["316 CDI High Roof", "319 CDI Panel", "516 CDI 4x4"], colours: ["Obsidian Black", "Tenorite Grey"],
    features: ["AIR_CONDITIONING", "POWER_STEERING", "ABS", "AIRBAGS", "REVERSE_CAMERA", "CRUISE_CONTROL", "BLUETOOTH"],
    blurb: "High roof panel van with a new clutch pack, roof vents and a full service record.",
  },
  xclass: {
    name: "Mercedes-Benz X-Class", brandId: 21, brand: "mercedes-benz", modelId: 191, model: "x-class", categoryId: CATEGORY.pickups, bodyTypeId: 10,
    fuel: "DIESEL", transmission: "AUTOMATIC", engineCc: 2298, years: [2018, 2020], price: [15_900_000, 22_500_000],
    trims: ["X 250d Power", "X 350d 4Matic", "X 250d Progressive"], colours: ["Obsidian Black", "Bering White"],
    features: ["AIR_CONDITIONING", "ABS", "AIRBAGS", "REVERSE_CAMERA", "CRUISE_CONTROL", "NAVIGATION", "LEATHER_SEATS", "FOUR_WHEEL_DRIVE", "ALLOY_WHEELS"],
    blurb: "Double cab with a roller-shutter tray, tow bar and off-road tyres on 18-inch wheels.",
  },
  xpulse: {
    name: "Hero XPulse 200", brandId: 16, brand: "hero", modelId: 192, model: "xpulse-200", categoryId: CATEGORY.motorcycles, bodyTypeId: 14,
    fuel: "PETROL", transmission: "MANUAL", engineCc: 199, years: [2021, 2024], price: [960_000, 1_380_000],
    trims: ["4V Pro", "4V Rally Edition", "4V"], colours: ["Black Sports Red", "Matte Shadow Black"],
    features: ["ABS"],
    blurb: "Adventure bike with the rally kit, hand guards and a tank bag. Serviced every 3,000 km.",
  },
  pulsar: {
    name: "Bajaj Pulsar NS200", brandId: 14, brand: "bajaj", modelId: 113, model: "pulsar-ns200", categoryId: CATEGORY.motorcycles, bodyTypeId: 14,
    fuel: "PETROL", transmission: "MANUAL", engineCc: 199, years: [2019, 2024], price: [690_000, 1_060_000],
    trims: ["ABS", "Fi ABS"], colours: ["Pewter Grey", "Metallic Pearl White", "Glossy Ebony Black"],
    features: ["ABS"],
    blurb: "Street naked bike, single owner, new chain and sprockets, both tyres above half.",
  },
  bajaj: {
    name: "Bajaj RE 4-Stroke", brandId: 14, brand: "bajaj", modelId: 109, model: "re-4-stroke", categoryId: CATEGORY.threeWheelers, bodyTypeId: 15,
    fuel: "PETROL", transmission: "MANUAL", engineCc: 236, years: [2016, 2023], price: [1_650_000, 2_650_000],
    trims: ["", "Compact"], colours: ["Black", "Black and orange"],
    features: [],
    blurb: "Hire three-wheeler with a new hood, meter and canopy lights. Engine never opened.",
  },
  actros: {
    name: "Mercedes-Benz Actros", brandId: 21, brand: "mercedes-benz", modelId: 193, model: "actros", categoryId: CATEGORY.lorries, bodyTypeId: 16,
    fuel: "DIESEL", transmission: "AUTOMATIC", engineCc: 12809, years: [2015, 2021], price: [29_000_000, 56_000_000],
    trims: ["2545 L", "2645 LS 6x4", "1845 LS"], colours: ["Obsidian Black", "Graphite Grey"],
    features: ["AIR_CONDITIONING", "POWER_STEERING", "ABS", "CRUISE_CONTROL"],
    blurb: "Prime mover with PowerShift, sleeper cab and a 5th wheel serviced last month.",
  },
  tourismo: {
    name: "Mercedes-Benz Tourismo", brandId: 21, brand: "mercedes-benz", modelId: 194, model: "tourismo", categoryId: CATEGORY.buses, bodyTypeId: 18,
    fuel: "DIESEL", transmission: "AUTOMATIC", engineCc: 10677, years: [2014, 2020], price: [46_000_000, 86_000_000],
    trims: ["RHD 49 seats", "M 51 seats", "L 55 seats"], colours: ["Obsidian Black"],
    features: ["AIR_CONDITIONING", "POWER_STEERING", "ABS", "CRUISE_CONTROL"],
    blurb: "Tourist coach with reclining seats, a toilet, a fridge and full luggage bays.",
  },
  viking: {
    name: "Ashok Leyland Viking", brandId: 19, brand: "ashok-leyland", modelId: 139, model: "viking", categoryId: CATEGORY.buses, bodyTypeId: 18,
    fuel: "DIESEL", transmission: "MANUAL", engineCc: 5759, years: [2012, 2020], price: [9_200_000, 19_500_000],
    trims: ["54 seater", "City 42 seats"], colours: ["Black", "Graphite"],
    features: ["POWER_STEERING"],
    blurb: "Route bus with a fresh body, new upholstery and a renewed route permit.",
  },
};

/** Dealers: each has a store with a published website. */
export const DEALERS = [
  { key: "colombo", first: "Ruwan", last: "Perera", store: "Colombo Prestige Motors", handle: "colombo-prestige", city: "Colombo",
    template: "marketwave", cover: "hero/suv.jpg", colour: "#be3f0c", lat: 6.9022, lng: 79.8612, address: "No. 48, Duplication Road",
    tagline: "Performance and luxury, inspected to the last bolt", stock: { mustang: 4, gclass: 4, thar: 1 } },
  { key: "kandy", first: "Dinesh", last: "Bandara", store: "Kandy Hill Autos", handle: "kandy-hill-autos", city: "Kandy",
    template: "marketwave", cover: "hero/car.jpg", colour: "#111214", lat: 7.2906, lng: 80.6337, address: "No. 211, Peradeniya Road",
    tagline: "Hill-country SUVs and pickups, ready for any road", stock: { thar: 3, xclass: 3, mustang: 1 } },
  { key: "kurunegala", first: "Sajith", last: "Rathnayake", store: "Kurunegala Van & Cab", handle: "kurunegala-van-cab", city: "Kurunegala",
    template: "marketwave", cover: "hero/lorry.jpg", colour: "#ff5a1f", lat: 7.4863, lng: 80.3623, address: "No. 17, Puttalam Road",
    tagline: "Vans and double cabs for work and family", stock: { sprinter: 4, xclass: 2 } },
  { key: "galle", first: "Chaminda", last: "Wickramasinghe", store: "Galle Coast Commercials", handle: "galle-coast", city: "Galle",
    template: "bold", cover: "hero/lorry.jpg", colour: "#dc2626", lat: 6.0535, lng: 80.221, address: "No. 5, Matara Road",
    tagline: "Trucks, prime movers and coaches", stock: { actros: 5, tourismo: 2, viking: 1 } },
  { key: "negombo", first: "Kasun", last: "Fernando", store: "Negombo Bike Hub", handle: "negombo-bike-hub", city: "Negombo",
    template: "minimal", cover: "hero/motorcycle.jpg", colour: "#111827", lat: 7.2083, lng: 79.8358, address: "No. 92, Main Street",
    tagline: "Bikes and three-wheelers, checked and ready", stock: { xpulse: 4, pulsar: 4, bajaj: 2 } },
  { key: "jaffna", first: "Kumaran", last: "Sivakumar", store: "Jaffna Fleet Sales", handle: "jaffna-fleet", city: "Jaffna",
    template: "marketwave", cover: "hero/bus.jpg", colour: "#be3f0c", lat: 9.6615, lng: 80.0255, address: "No. 30, Hospital Road",
    tagline: "Buses and vans for operators in the north", stock: { viking: 2, tourismo: 1, sprinter: 2, actros: 1 } },
];

/** Private sellers: a vehicle or two each. */
export const SELLERS = [
  { key: "nimal", first: "Nimal", last: "Jayasuriya", city: "Nugegoda", stock: { mustang: 1, bajaj: 1 } },
  { key: "shanika", first: "Shanika", last: "Rajapaksha", city: "Kandy", stock: { thar: 1, bajaj: 1 } },
  { key: "tharindu", first: "Tharindu", last: "Silva", city: "Matara", stock: { xpulse: 1, bajaj: 1 } },
  { key: "ayesha", first: "Ayesha", last: "Mohamed", city: "Kalutara", stock: { pulsar: 1, bajaj: 1 } },
  { key: "pradeep", first: "Pradeep", last: "Gunasekara", city: "Gampaha", stock: { bajaj: 2 } },
  { key: "ishara", first: "Ishara", last: "De Silva", city: "Ratnapura", stock: { viking: 1, bajaj: 1 } },
];

/** Buyers: wanted requests, bids, reservations, chats, garages and saved ads. */
export const BUYERS = [
  { key: "malsha", first: "Malsha", last: "Herath", city: "Kandy" },
  { key: "ravindu", first: "Ravindu", last: "Abeysekara", city: "Colombo" },
  { key: "sanduni", first: "Sanduni", last: "Weerasinghe", city: "Galle" },
  { key: "lahiru", first: "Lahiru", last: "Senanayake", city: "Kurunegala" },
  { key: "hiruni", first: "Hiruni", last: "Karunaratne", city: "Negombo" },
  { key: "dilan", first: "Dilan", last: "Kumara", city: "Jaffna" },
];

/**
 * Customers of a dealer's own website, with accounts there only (not on MarketWave). Nadeesha
 * pre-ordered the G-Class on the site; Kasun asked about a Mustang. Both saved a vehicle.
 */
export const SITE_CUSTOMERS = [
  { key: "nadeesha", first: "Nadeesha", last: "Fernando", city: "Colombo", dealer: "colombo",
    preorder: { model: "gclass", stage: "ordered", phone: "+94 70 000 0401" }, saves: ["gclass"] },
  { key: "kasun", first: "Kasun", last: "Jayawardena", city: "Dehiwala", dealer: "colombo",
    chat: { model: "mustang", messages: ["Is the Mustang's service history with you?", "Yes, every service since it landed. Come and see the book.", "Great, I'll come on Saturday."] },
    saves: ["mustang"] },
];

/** Posted before any ads, so new ads that fit are matched to them. */
export const WANTED = [
  { buyer: "malsha", title: "Mahindra Thar 4x4 near Kandy", description: "Hard top preferred, under 60,000 km. Cash buyer.",
    filters: { brand: "mahindra", model: "thar", priceMax: "13500000", near: "kandy", radiusKm: "50" } },
  { buyer: "ravindu", title: "Ford Mustang GT, 2018 or newer", description: "Black or grey, automatic, no accident history.",
    filters: { brand: "ford", model: "mustang", yearMin: "2018" } },
  { buyer: "sanduni", title: "Three-wheeler for hire in Galle", description: "Petrol, good engine, papers in order.",
    filters: { category: "three-wheelers", priceMax: "2400000" } },
  { buyer: "lahiru", title: "High roof van for a family business", description: "Diesel, automatic if possible.",
    filters: { category: "vans", fuel: "diesel" } },
  { buyer: "hiruni", title: "Adventure bike under 1.3 million", description: "XPulse or similar, with service records.",
    filters: { category: "motorcycles", priceMax: "1300000" } },
  { buyer: "dilan", title: "Coach for a tour company", description: "45 seats or more, air-conditioned.",
    filters: { category: "buses", priceMin: "30000000" } },
];

/** Live auctions on dealer ads: [dealer, model, hours to run]. */
export const AUCTIONS = [
  ["colombo", "mustang", 30],
  ["kandy", "thar", 70],
  ["galle", "actros", 140],
  ["negombo", "xpulse", 6],
];

/**
 * Dealers' vehicles on their way: when they arrive, where from, how many places, and who has
 * registered, how far the dealer has moved each person (stage keys are the default stages:
 * registered, ordered, leaving, shipping, port, customs, ready, delivered), and any deposit.
 */
export const PREORDERS = [
  {
    dealer: "colombo", model: "gclass", trim: "G 63 AMG", year: 2025, condition: "RECONDITIONED", mileageKm: 4_800,
    price: 152_000_000, arrivesIn: 2, origin: "JP", places: 6,
    note: "Imported to order from Japan; the price includes registration.",
    broadcast: "The first three G-Classes cleared inspection at Yokohama today. Shipping dates next week.",
    registrations: [
      { buyer: "ravindu", stage: "shipping", deposit: 5_000_000 },
      { buyer: "malsha", stage: "ordered", deposit: 3_000_000 },
      { buyer: "sanduni", stage: "registered" },
    ],
  },
  {
    dealer: "kurunegala", model: "sprinter", trim: "316 CDI High Roof", year: 2024, condition: "RECONDITIONED", mileageKm: 12_000,
    price: 33_500_000, arrivesIn: 1, origin: "DE", places: 3,
    note: "Due in three weeks, delivered registered and ready for passenger permits.",
    registrations: [
      { buyer: "lahiru", stage: "customs", deposit: 1_000_000 },
      { buyer: "hiruni", stage: "port", deposit: 1_000_000 },
      { buyer: "dilan", stage: "port" },
    ],
  },
  {
    dealer: "negombo", model: "xpulse", trim: "4V Pro", year: 2026, condition: "BRAND_NEW", mileageKm: 0,
    price: 1_420_000, arrivesIn: 3, origin: "IN", places: 20,
    note: "The new batch from India. Register now; we call everyone when the bikes land.",
    registrations: [
      { buyer: "malsha", stage: "registered" },
      { buyer: "ravindu", stage: "registered" },
    ],
  },
];

/** Buyers asking sellers about ads, and the replies. */
export const CHATS = [
  { buyer: "malsha", seller: "kandy", model: "thar", messages: ["Is this vehicle still available?", "Yes, it is. Would you like to see it this weekend?", "Saturday morning works for me."] },
  { buyer: "ravindu", seller: "colombo", model: "mustang", messages: ["Is the price negotiable?", "A little, for a quick sale. Come and drive it first.", "Great, I'll call you to fix a time."] },
  { buyer: "hiruni", seller: "negombo", model: "pulsar", messages: ["Has it had any accidents?", "None. It is single owner with the service book."] },
];

/** Vehicles buyers own, valued in My Garage. */
export const GARAGE = [
  { buyer: "malsha", model: "thar", year: 2022, mileageKm: 38_000, nickname: "Weekend 4x4" },
  { buyer: "ravindu", model: "mustang", year: 2018, mileageKm: 41_000, nickname: "The coupe" },
  { buyer: "sanduni", model: "bajaj", year: 2019, mileageKm: 62_000, nickname: "Hire three-wheeler" },
];

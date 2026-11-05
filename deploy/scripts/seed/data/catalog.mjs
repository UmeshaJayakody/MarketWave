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

/** People who list stations (service, wash and EV charging) on the station finder. */
export const STATION_OWNERS = [
  { key: "asanka", first: "Asanka", last: "Wijesinghe", city: "Kandy" },
  { key: "mahesh", first: "Mahesh", last: "Kularatne", city: "Colombo" },
  { key: "priyanka", first: "Priyanka", last: "Dissanayake", city: "Colombo" },
  { key: "rohan", first: "Rohan", last: "Thevarajah", city: "Jaffna" },
];

const SERVICE_MENU = [
  { name: "Full service (petrol)", description: "Engine oil, oil and air filters, plugs, and a 40-point check", price: 14_500, minutes: 120 },
  { name: "Full service (diesel)", description: "Engine oil, all filters, injector check and a 40-point check", price: 18_500, minutes: 150 },
  { name: "Oil and filter change", price: 7_500, minutes: 45 },
  { name: "Wheel alignment and balancing", price: 4_500, minutes: 45 },
  { name: "Brake pads and discs", description: "Priced after we see the vehicle", minutes: 90 },
  { name: "Air conditioning gas and service", price: 6_500, minutes: 60 },
  { name: "Hybrid battery health check", price: 4_000, minutes: 30 },
];
const WASH_MENU = [
  { name: "Body wash", price: 1_500, minutes: 30 },
  { name: "Body wash and interior vacuum", price: 2_500, minutes: 45 },
  { name: "Engine and undercarriage wash", price: 2_200, minutes: 40 },
  { name: "Full detail", description: "Polish, wax, upholstery shampoo and dashboard treatment", price: 12_000, minutes: 180 },
  { name: "Ceramic coating", description: "Priced by vehicle size", minutes: 360 },
];
const CHARGE_MENU = [
  { name: "DC fast charging", description: "Rs 95 per kWh, paid by card or in the ChargeNet app" },
  { name: "AC charging", description: "Rs 70 per kWh" },
];

const WEEKDAYS = ["MON", "TUE", "WED", "THU", "FRI"];
const EVERY_DAY = [...WEEKDAYS, "SAT", "SUN"];
const workshopHours = [...WEEKDAYS, "SAT"].map((day) => ({ day, opens: "08:00", closes: day === "SAT" ? "14:00" : "18:00" }));
const washHours = EVERY_DAY.map((day) => ({ day, opens: "07:00", closes: "19:00" }));
const allDay = EVERY_DAY.map((day) => ({ day, opens: "00:00", closes: "23:59" }));

/**
 * Stations across the island. `status`: approved unless PENDING (left for the admin's queue).
 * Covers are left out: there are no photos of garages or chargers in the demo set.
 */
export const STATIONS = [
  { owner: "asanka", name: "Lanka Auto Care Kandy", types: ["SERVICE", "WASH"], city: "Kandy", lat: 7.2879, lng: 80.6272,
    address: "No. 112, Peradeniya Road", phone: "081 222 4410", whatsapp: "077 410 2201", colour: "#be3f0c",
    description: "Servicing and repairs for Japanese and European cars since 1998, with a wash bay out back. Hybrid specialists.",
    services: [...SERVICE_MENU, WASH_MENU[0], WASH_MENU[1]], hours: workshopHours, bays: 3, slotMinutes: 60,
    offer: { title: "Free body wash with every full service", priceLabel: "Save Rs 1,500", days: 30 } },
  { owner: "asanka", name: "Lanka Auto Care Nugegoda", types: ["SERVICE"], city: "Nugegoda", lat: 6.8721, lng: 79.8885,
    address: "No. 54, High Level Road", phone: "011 281 7720", whatsapp: "077 410 2202", colour: "#be3f0c",
    description: "Quick services and tyres on the High Level Road. Most services done while you wait.",
    services: SERVICE_MENU.slice(0, 6), hours: workshopHours, bays: 4, slotMinutes: 60 },
  { owner: "asanka", name: "Lanka Auto Care Kurunegala", types: ["SERVICE", "WASH"], city: "Kurunegala", lat: 7.4818, lng: 80.3609,
    address: "No. 9, Kandy Road", phone: "037 222 9031", colour: "#be3f0c",
    description: "Vans, cabs and family cars. Diesel servicing and a two-bay wash.",
    services: [SERVICE_MENU[1], SERVICE_MENU[2], SERVICE_MENU[3], WASH_MENU[0], WASH_MENU[2]], hours: workshopHours, bays: 2, slotMinutes: 60 },
  { owner: "asanka", name: "Lanka Auto Care Ratnapura", types: ["SERVICE"], city: "Ratnapura", lat: 6.6806, lng: 80.4022,
    address: "No. 31, Colombo Road", phone: "045 222 6612", colour: "#be3f0c",
    description: "Servicing, brakes and suspension for the hill roads.",
    services: SERVICE_MENU.slice(0, 5), hours: workshopHours, bays: 2, slotMinutes: 60 },
  { owner: "mahesh", name: "Sparkle Car Spa Colombo 7", types: ["WASH"], city: "Colombo", lat: 6.9063, lng: 79.8669,
    address: "No. 18, Ward Place", phone: "011 269 5500", whatsapp: "076 550 1100", colour: "#111214",
    description: "Hand wash and detailing in the heart of Colombo. Wait in our air-conditioned lounge.",
    services: WASH_MENU, hours: washHours, bays: 4, slotMinutes: 30,
    offer: { title: "Weekday full detail", description: "Monday to Thursday, booked online", priceLabel: "Rs 9,900", days: 21 } },
  { owner: "mahesh", name: "Sparkle Car Spa Negombo", types: ["WASH"], city: "Negombo", lat: 7.2106, lng: 79.8424,
    address: "No. 220, Lewis Place", phone: "031 223 4400", whatsapp: "076 550 1101", colour: "#111214",
    description: "Sea air is hard on paint. Wash, wax and underbody rinse by the beach road.",
    services: WASH_MENU.slice(0, 4), hours: washHours, bays: 3, slotMinutes: 30 },
  { owner: "mahesh", name: "Sparkle Car Spa Galle", types: ["WASH", "SERVICE"], city: "Galle", lat: 6.0461, lng: 80.2108,
    address: "No. 7, Wakwella Road", phone: "091 223 8800", colour: "#111214",
    description: "Washing and detailing, with oil changes while you wait.",
    services: [...WASH_MENU.slice(0, 4), SERVICE_MENU[2]], hours: washHours, bays: 2, slotMinutes: 30 },
  { owner: "priyanka", name: "ChargeNet Colombo Fort", types: ["CHARGING"], city: "Colombo", lat: 6.9344, lng: 79.8428,
    address: "World Trade Center car park, Echelon Square", phone: "011 744 0600", whatsapp: "070 744 0600", colour: "#ff5a1f",
    description: "Fast chargers on level 2 of the WTC car park, open around the clock. Parking is free while you charge.",
    chargers: [{ connector: "CCS2", powerKw: 60, howMany: 2 }, { connector: "TYPE2", powerKw: 22, howMany: 4 }],
    services: CHARGE_MENU, hours: allDay, bays: 2, slotMinutes: 60 },
  { owner: "priyanka", name: "ChargeNet Kandy City Centre", types: ["CHARGING"], city: "Kandy", lat: 7.2935, lng: 80.6378,
    address: "Kandy City Centre, Dalada Veediya", phone: "081 744 0601", colour: "#ff5a1f",
    description: "Charge while you shop. CCS2, and CHAdeMO for older Leafs.",
    chargers: [{ connector: "CCS2", powerKw: 50, howMany: 2 }, { connector: "CHADEMO", powerKw: 50, howMany: 1 },
      { connector: "TYPE2", powerKw: 22, howMany: 2 }],
    services: CHARGE_MENU, hours: EVERY_DAY.map((day) => ({ day, opens: "08:00", closes: "22:00" })), bays: 3, slotMinutes: 60,
    offer: { title: "Night charging at half price", description: "From 8 PM to closing", priceLabel: "Rs 48 per kWh", days: 45 } },
  { owner: "priyanka", name: "ChargeNet Galle Fort", types: ["CHARGING"], city: "Galle", lat: 6.0275, lng: 80.2168,
    address: "Church Street car park", phone: "091 744 0602", colour: "#ff5a1f",
    description: "Charge inside the fort walls and walk the ramparts.",
    chargers: [{ connector: "CCS2", powerKw: 60, howMany: 1 }, { connector: "TYPE2", powerKw: 22, howMany: 2 }],
    services: CHARGE_MENU, hours: allDay, bays: 1, slotMinutes: 60 },
  { owner: "priyanka", name: "ChargeNet Kottawa Interchange", types: ["CHARGING", "WASH"], city: "Kottawa", lat: 6.8412, lng: 79.9651,
    address: "Southern Expressway, Kottawa entrance", phone: "011 744 0603", colour: "#ff5a1f",
    description: "The fastest chargers on the way south, and a wash bay while you wait. GB/T for Chinese-market cars.",
    chargers: [{ connector: "CCS2", powerKw: 120, howMany: 4 }, { connector: "GBT", powerKw: 60, howMany: 2 }],
    services: [CHARGE_MENU[0], WASH_MENU[0]], hours: allDay, bays: 4, slotMinutes: 30 },
  { owner: "rohan", name: "Jaffna Motor Works", types: ["SERVICE"], city: "Jaffna", lat: 9.6684, lng: 80.0118,
    address: "No. 64, Stanley Road", phone: "021 222 5530", whatsapp: "077 553 0021", colour: "#111214",
    description: "Buses, vans and lorries as well as cars. Engine overhauls and heavy servicing.",
    services: [SERVICE_MENU[1], SERVICE_MENU[2], SERVICE_MENU[3], SERVICE_MENU[4],
      { name: "Bus and lorry full service", description: "Priced by vehicle", minutes: 240 }],
    hours: workshopHours, bays: 3, slotMinutes: 60 },
  { owner: "rohan", name: "Point Pedro Quick Wash", types: ["WASH"], city: "Point Pedro", lat: 9.8167, lng: 80.2333,
    address: "Hospital Road", phone: "021 226 1144", colour: "#111214", status: "PENDING",
    description: "A new wash by the harbour.", services: WASH_MENU.slice(0, 2), hours: washHours, bays: 1, slotMinutes: 30 },
];

/** Buyers' reviews of stations, some with the owner's reply. */
export const STATION_REVIEWS = [
  { station: "Lanka Auto Care Kandy", author: "malsha", rating: 5,
    comment: "Explained exactly what the Thar needed and what could wait. Done before lunch.",
    reply: "Thank you, Malsha. See you at the next service!" },
  { station: "Lanka Auto Care Kandy", author: "lahiru", rating: 4, comment: "Good work, a little wait on a Saturday." },
  { station: "Lanka Auto Care Kurunegala", author: "lahiru", rating: 3,
    comment: "The service was fine but the wash missed the wheels.",
    reply: "Sorry about that, Lahiru. Come by and we'll redo them free." },
  { station: "Sparkle Car Spa Colombo 7", author: "ravindu", rating: 5, comment: "The Mustang has never looked this good." },
  { station: "Sparkle Car Spa Negombo", author: "hiruni", rating: 5, comment: "Quick, friendly and careful with the paint." },
  { station: "ChargeNet Colombo Fort", author: "ravindu", rating: 4, comment: "Reliable chargers. The car park entrance is easy to miss." },
  { station: "ChargeNet Kandy City Centre", author: "malsha", rating: 5, comment: "Charged while we had dinner. Both CCS2 points worked." },
  { station: "ChargeNet Galle Fort", author: "sanduni", rating: 4, comment: "Only one fast charger, so book ahead on weekends." },
  { station: "Jaffna Motor Works", author: "dilan", rating: 5, comment: "They keep our school bus running. Fair prices." },
];

/**
 * Bookings: days ahead (in Sri Lanka), which of that day's times, and what the owner did
 * (REQUESTED is left waiting in the owner's inbox).
 */
export const STATION_BOOKINGS = [
  { station: "Lanka Auto Care Kandy", customer: "malsha", service: "Full service (petrol)", daysAhead: 2, slot: 1, answer: "ACCEPTED",
    message: "Please bring the service book." },
  { station: "Lanka Auto Care Kandy", customer: "ravindu", service: "Hybrid battery health check", daysAhead: 3, slot: 3, answer: "REQUESTED" },
  { station: "Sparkle Car Spa Colombo 7", customer: "ravindu", service: "Full detail", daysAhead: 4, slot: 2, answer: "ACCEPTED" },
  { station: "Lanka Auto Care Kurunegala", customer: "lahiru", service: "Full service (diesel)", daysAhead: 2, slot: 0, answer: "DECLINED",
    message: "We're fully booked that morning. Could you come at 2 PM instead?" },
  { station: "ChargeNet Kandy City Centre", customer: "malsha", daysAhead: 1, slot: 10, answer: "REQUESTED" },
];

/** People and businesses who rent out vehicles. */
export const RENTAL_HOSTS = [
  { key: "suresh", first: "Suresh", last: "Wijeratne", city: "Kandy", name: "Kandy Tour Wheels", kind: "BUSINESS",
    phone: "081 223 4455", whatsapp: "077 223 4455", lat: 7.2955, lng: 80.6356, colour: "#be3f0c",
    about: "Self-drive SUVs, tuk-tuks for the hill country and vans with friendly drivers who know every road to Ella and Nuwara Eliya." },
  { key: "dilini", first: "Dilini", last: "Abeywardena", city: "Colombo", name: "Colombo Luxe Rentals", kind: "BUSINESS",
    phone: "011 255 8800", whatsapp: "076 255 8800", lat: 6.9036, lng: 79.8553, colour: "#111214",
    about: "Sports cars for the weekend and a chauffeured G-Class for weddings and homecomings." },
  { key: "kavinda", first: "Kavinda", last: "Liyanage", city: "Galle", name: "Southern Coast Rides", kind: "BUSINESS",
    phone: "091 224 6677", whatsapp: "070 224 6677", lat: 6.0329, lng: 80.2168, colour: "#ff5a1f",
    about: "Motorbikes and tuk-tuks for the south coast. Helmets and a beach map with every rental." },
  { key: "nuwan", first: "Nuwan", last: "Peiris", city: "Negombo", name: "Nuwan Peiris", kind: "INDIVIDUAL",
    phone: "077 912 3456", lat: 7.2089, lng: 79.8397, colour: "#111214",
    about: "I rent out my double cab when I'm not using it. Good for moving house or a surf trip." },
  { key: "ganesh", first: "Ganesh", last: "Murugan", city: "Jaffna", name: "Northern Coach Hire", kind: "BUSINESS",
    phone: "021 222 7788", whatsapp: "077 222 7788", lat: 9.6647, lng: 80.0219, colour: "#be3f0c",
    about: "Coaches with experienced drivers for pilgrimages, school trips and weddings across the island." },
];

/** Vehicles for rent. `photos`: a photo set from lib/photos.mjs. */
export const RENTAL_VEHICLES = [
  { host: "suresh", photos: "thar", title: "Mahindra Thar 4x4, self-drive", category: "SUV", make: "Mahindra", model: "Thar",
    year: 2023, transmission: "MANUAL", fuel: "DIESEL", seats: 4, luggage: 2, features: ["4x4", "Bluetooth", "Roof rack"],
    dailyRate: 14_000, weeklyRate: 84_000, kmPerDay: 150, extraKmRate: 50, deposit: 50_000, driverOption: "EITHER",
    driverDailyRate: 4_000, minDays: 2, maxDays: 30, rules: "No off-road driving in the rain. Return with a full tank." },
  { host: "suresh", photos: "sprinter", title: "Mercedes Sprinter 14-seater with driver", category: "VAN", make: "Mercedes-Benz",
    model: "Sprinter", year: 2019, transmission: "MANUAL", fuel: "DIESEL", seats: 14, luggage: 10, features: ["A/C", "Reclining seats", "USB charging"],
    dailyRate: 22_000, kmPerDay: 200, extraKmRate: 90, driverOption: "WITH_DRIVER", driverDailyRate: 3_500, minDays: 1, maxDays: 21,
    rules: "The driver's meals and stay are on you on overnight trips." },
  { host: "suresh", photos: "bajaj", title: "Bajaj tuk-tuk, self-drive", category: "THREE_WHEELER", make: "Bajaj", model: "RE",
    year: 2022, transmission: "MANUAL", fuel: "PETROL", seats: 3, luggage: 1, features: ["Phone holder", "Rain covers"],
    dailyRate: 4_500, weeklyRate: 27_000, deposit: 20_000, driverOption: "SELF_DRIVE", minDays: 2, maxDays: 30,
    rules: "A Sri Lankan or international licence for three-wheelers. We show you how to drive it." },
  { host: "dilini", photos: "mustang", title: "Ford Mustang GT convertible", category: "CAR", make: "Ford", model: "Mustang",
    year: 2020, transmission: "AUTOMATIC", fuel: "PETROL", seats: 4, luggage: 2, features: ["Convertible", "Leather", "Apple CarPlay"],
    dailyRate: 45_000, kmPerDay: 200, extraKmRate: 150, deposit: 150_000, driverOption: "SELF_DRIVE", minDays: 1, maxDays: 7,
    minAge: 25, licenceYears: 5, rules: "Weekend rentals from Friday 4 PM to Monday 10 AM count as two days." },
  { host: "dilini", photos: "gclass", title: "Mercedes G-Class with chauffeur, weddings", category: "SUV", make: "Mercedes-Benz",
    model: "G-Class", year: 2021, transmission: "AUTOMATIC", fuel: "PETROL", seats: 4, luggage: 2, features: ["Decorations on request", "Chauffeur in uniform"],
    dailyRate: 85_000, kmPerDay: 100, extraKmRate: 250, driverOption: "WITH_DRIVER", driverDailyRate: 5_000, minDays: 1, maxDays: 3,
    rules: "Flowers and ribbons by arrangement." },
  { host: "kavinda", photos: "xpulse", title: "Hero XPulse 200 trail bike", category: "MOTORCYCLE", make: "Hero", model: "XPulse 200",
    year: 2024, transmission: "MANUAL", fuel: "PETROL", seats: 2, features: ["Two helmets", "Phone mount", "Lock"],
    dailyRate: 3_500, weeklyRate: 21_000, deposit: 15_000, driverOption: "SELF_DRIVE", minDays: 1, maxDays: 30, minAge: 21, licenceYears: 1 },
  { host: "kavinda", photos: "bajaj", title: "Tuk-tuk for the south coast", category: "THREE_WHEELER", make: "Bajaj", model: "RE",
    year: 2021, transmission: "MANUAL", fuel: "PETROL", seats: 3, features: ["Surfboard rack", "Bluetooth speaker"],
    dailyRate: 4_000, weeklyRate: 24_000, deposit: 20_000, driverOption: "EITHER", driverDailyRate: 3_000, minDays: 1, maxDays: 30 },
  { host: "nuwan", photos: "xclass", title: "Mercedes X-Class double cab", category: "PICKUP", make: "Mercedes-Benz", model: "X-Class",
    year: 2019, transmission: "AUTOMATIC", fuel: "DIESEL", seats: 5, luggage: 4, features: ["Tow bar", "Tub liner"],
    dailyRate: 16_000, kmPerDay: 150, extraKmRate: 60, deposit: 40_000, driverOption: "EITHER", driverDailyRate: 3_500,
    minDays: 1, maxDays: 10 },
  { host: "ganesh", photos: "tourismo", title: "Mercedes Tourismo 45-seater coach", category: "BUS", make: "Mercedes-Benz",
    model: "Tourismo", year: 2018, transmission: "MANUAL", fuel: "DIESEL", seats: 45, luggage: 40, features: ["A/C", "Reclining seats", "PA system", "TV"],
    dailyRate: 65_000, kmPerDay: 250, extraKmRate: 220, driverOption: "WITH_DRIVER", driverDailyRate: 6_000, minDays: 1, maxDays: 14,
    rules: "Price includes the conductor. Highway tolls and parking are extra." },
];

/**
 * Renters' requests. `inDays`: the pickup day from today; `answer`: what the owner did. A
 * `review` needs the rental done, so those start today and are marked returned straight away.
 */
export const RENTAL_BOOKINGS = [
  { vehicle: "Mahindra Thar 4x4, self-drive", renter: "malsha", inDays: 0, days: 2, driver: false, answer: "COMPLETED",
    review: { rating: 5, comment: "Perfect for the hill roads. Suresh met us at the station.", reply: "Thanks, Malsha! Come back for Ella." } },
  { vehicle: "Mercedes Sprinter 14-seater with driver", renter: "ravindu", inDays: 0, days: 1, driver: true, answer: "COMPLETED",
    review: { rating: 4, comment: "Clean van and a careful driver. A/C was a bit weak at the back." } },
  { vehicle: "Ford Mustang GT convertible", renter: "sanduni", inDays: 0, days: 1, driver: false, answer: "COMPLETED",
    review: { rating: 5, comment: "Best birthday weekend. Spotless car." } },
  { vehicle: "Tuk-tuk for the south coast", renter: "hiruni", inDays: 0, days: 1, driver: true, answer: "COMPLETED",
    review: { rating: 5, comment: "Our driver showed us beaches we'd never have found." } },
  { vehicle: "Mahindra Thar 4x4, self-drive", renter: "ravindu", inDays: 9, days: 3, driver: false, answer: "ACCEPTED", deposit: true },
  { vehicle: "Mercedes Tourismo 45-seater coach", renter: "dilan", inDays: 20, days: 2, driver: true, answer: "ACCEPTED",
    message: "Staff trip to Trincomalee, 40 people." },
  { vehicle: "Mercedes G-Class with chauffeur, weddings", renter: "lahiru", inDays: 35, days: 1, driver: true, answer: "REQUESTED",
    message: "Our wedding in Kurunegala. Could you decorate it in white?" },
  { vehicle: "Hero XPulse 200 trail bike", renter: "malsha", inDays: 14, days: 4, driver: false, answer: "DECLINED",
    reply: "It's booked that week. The week after is free." },
];

/**
 * The trip planner: two rental owners also run buses for group trips, each bus with its own
 * driver and conductor. `photos`: a photo set from lib/photos.mjs.
 */
export const TRIP_CREW = [
  { host: "ganesh", role: "DRIVER", name: "Sivakumar Rajan", yearsExperience: 25, busYears: 18, licenceClass: "D1", accidentFreeYears: 15,
    firstAidTrained: true, languages: "Tamil, Sinhala, English", regions: "The north, the cultural triangle and the hill country",
    about: "Has driven pilgrim groups to Kataragama and Anuradhapura for twenty years. Never in a hurry." },
  { host: "ganesh", role: "CONDUCTOR", name: "Tharshan Nadarajah", yearsExperience: 8, firstAidTrained: true, languages: "Tamil, English",
    about: "Looks after luggage, tickets at the sites, and the group's tea stops." },
  { host: "ganesh", role: "DRIVER", name: "Mohan Selvaraj", yearsExperience: 14, busYears: 10, licenceClass: "D1", accidentFreeYears: 9,
    firstAidTrained: false, languages: "Tamil, Sinhala", regions: "The north and the west coast" },
  { host: "ganesh", role: "CONDUCTOR", name: "Kumaran Pillai", yearsExperience: 5, firstAidTrained: false, languages: "Tamil, Sinhala" },
  { host: "suresh", role: "DRIVER", name: "Bandula Rathnayake", yearsExperience: 30, busYears: 22, licenceClass: "D1", accidentFreeYears: 20,
    firstAidTrained: true, languages: "Sinhala, English", regions: "Hill country, Ella, Yala and the south",
    about: "Knows every bend between Kandy and Ella, and the best tea stops on the way." },
  { host: "suresh", role: "CONDUCTOR", name: "Chaminda Perera", yearsExperience: 12, firstAidTrained: true, languages: "Sinhala, English" },
];

export const TRIP_BUSES = [
  { host: "ganesh", photos: "tourismo", name: "Northern Star luxury coach", make: "Mercedes-Benz", model: "Tourismo", year: 2018,
    seats: 45, layout: "2x2", driver: "Sivakumar Rajan", conductor: "Tharshan Nadarajah", perKmRate: 260, minKmPerDay: 150,
    crewAllowance: 7_000, insurance: "Full cover with passenger cover", routePermit: "NTC tourist permit", serviced: 20,
    amenities: ["AIR_CONDITIONING", "RECLINING_SEATS", "LUGGAGE_HOLD", "TV", "SOUND_SYSTEM", "WIFI", "USB_CHARGING", "CURTAINS", "MICROPHONE",
      "FIRST_AID", "FIRE_EXTINGUISHER", "GPS_TRACKING"],
    overnightNote: "We arrange the crew's rooms on overnight trips; you give them meals.",
    description: "Our flagship coach: reclining leather seats, a big luggage hold and Wi-Fi for long days on the road." },
  { host: "ganesh", photos: "viking", name: "Pilgrim Express semi-luxury", make: "Ashok Leyland", model: "Viking", year: 2016,
    seats: 49, layout: "2x3", driver: "Mohan Selvaraj", conductor: "Kumaran Pillai", perKmRate: 190, minKmPerDay: 120,
    crewAllowance: 6_000, insurance: "Third party with passenger cover", routePermit: "NTC tourist permit", serviced: 45,
    amenities: ["AIR_CONDITIONING", "LUGGAGE_HOLD", "SOUND_SYSTEM", "MICROPHONE", "FIRST_AID", "FIRE_EXTINGUISHER"],
    description: "Plenty of seats for big pilgrim groups and school trips, at a friendly rate." },
  { host: "suresh", photos: "viking", name: "Kandy Hills tour coach", make: "Ashok Leyland", model: "Viking", year: 2019,
    seats: 37, layout: "2x2", driver: "Bandula Rathnayake", conductor: "Chaminda Perera", perKmRate: 210, minKmPerDay: 120,
    crewAllowance: 5_500, insurance: "Full cover with passenger cover", routePermit: "NTC tourist permit", serviced: 12,
    amenities: ["AIR_CONDITIONING", "RECLINING_SEATS", "LUGGAGE_HOLD", "SOUND_SYSTEM", "USB_CHARGING", "CURTAINS", "FIRST_AID"],
    overnightNote: "Bandula and Chaminda stay with the bus; their rooms are on us.",
    description: "Made for the hill country: a strong engine for the climbs and big windows for the views." },
];

const AT = {
  Kandy: [7.2906, 80.6337], Dambulla: [7.8567, 80.6492], Anuradhapura: [8.3114, 80.4037], Mihintale: [8.3509, 80.5163],
  Jaffna: [9.6615, 80.0255], Vavuniya: [8.7514, 80.4971], "Nuwara Eliya": [6.9497, 80.7891], Peradeniya: [7.269, 80.597],
  Colombo: [6.9271, 79.8612], Ella: [6.8667, 81.0466], Galle: [6.0535, 80.221], Bentota: [6.4256, 79.9958],
};
const stop = (day, time, town, note, overnight = false) => ({ day, time, place: town, at: AT[town] ?? null, note, overnight });

/**
 * Travellers' trips. `inDays`: the first day from today; stops' `day` counts from 0. `asks`: the
 * buses asked and how each answered; `confirm` books one; `review` follows a trip that's done.
 */
export const TRIPS = [
  { traveller: "malsha", title: "Family pilgrimage to Anuradhapura", purpose: "PILGRIMAGE", groupSize: 40, inDays: 21, days: 3,
    pickup: "Kandy", pickupPlace: "Kandy clock tower", notes: "Six elders in the group: gentle starts, please.",
    stops: [stop(0, "08:00", "Dambulla", "Cave temple"), stop(0, "15:00", "Anuradhapura", "Check in at the rest house", true),
      stop(1, "06:30", "Anuradhapura", "Sri Maha Bodhi and Ruwanwelisaya", true), stop(2, "07:00", "Mihintale", "Climb before the heat")],
    asks: [{ bus: "Northern Star luxury coach", amount: 165_000, note: "fuel, tolls and the crew's rooms", reply: "Sivakumar knows the sites well." },
      { bus: "Pilgrim Express semi-luxury", amount: 128_000, note: "fuel and tolls" }] },
  { traveller: "dilan", title: "Grade 10 school trip to the hills", purpose: "SCHOOL", groupSize: 45, inDays: 35, days: 4,
    pickup: "Jaffna", pickupPlace: "Jaffna Hindu College", notes: "Four teachers travel with the students.",
    stops: [stop(0, "12:30", "Vavuniya", "Lunch"), stop(0, "18:00", "Kandy", "Temple of the Tooth", true),
      stop(1, "09:00", "Peradeniya", "Botanical gardens"), stop(1, null, "Nuwara Eliya", "Gregory Lake", true),
      stop(2, null, "Nuwara Eliya", "Tea factory visit", true)],
    asks: [{ bus: "Northern Star luxury coach", amount: 285_000, note: "fuel, tolls and the crew's rooms", reply: "Happy to take the school again!" }],
    confirm: "Northern Star luxury coach" },
  { traveller: "ravindu", title: "Office outing to Ella", purpose: "STAFF", groupSize: 30, inDays: 12, days: 2,
    pickup: "Colombo", pickupPlace: "Colombo Fort railway station",
    stops: [stop(0, null, "Ella", "Little Adam's Peak", true), stop(1, "08:00", "Ella", "Nine Arch Bridge")],
    asks: [{ bus: "Kandy Hills tour coach" }] },
  { traveller: "sanduni", title: "Wedding party to Galle Fort", purpose: "WEDDING", groupSize: 35, inDays: 0, days: 1,
    pickup: "Colombo", pickupPlace: "Kollupitiya",
    stops: [stop(0, "10:00", "Bentota", "Photos on the beach"), stop(0, "14:00", "Galle", "The homecoming at Galle Fort")],
    asks: [{ bus: "Pilgrim Express semi-luxury", amount: 62_000, note: "fuel and tolls" }], confirm: "Pilgrim Express semi-luxury",
    review: { rating: 5, comment: "Mohan was calm the whole way and Kumaran kept the aunties happy. The bus was spotless.",
      reply: "Thank you, Sanduni! Congratulations to the couple." } },
];

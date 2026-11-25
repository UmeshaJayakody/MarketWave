/** One photo of a slide. */
export type HeroPhoto = {
  image: string;
  /** What the photo shows, for screen readers. */
  alt: string;
  /** Where the vehicle's centre sits across the photo, so narrow crops keep it in view. */
  focusX: string;
};

/** The home hero's slides: one vehicle type each, linking to its search. */
export type HeroSlide = HeroPhoto & {
  label: string;
  href: string;
  /** The same vehicle by day, shown in the light theme (the fields above are the night photo, for the dark theme). */
  day: HeroPhoto;
};

export const HERO_SLIDES: HeroSlide[] = [
  { image: "/images/hero/suv.jpg", alt: "A black Mercedes-Benz G-Class driving through a city at night",
    label: "SUVs & Jeeps", href: "/vehicles?category=suvs", focusX: "50%",
    day: { image: "/images/hero/suv-day.jpg", alt: "A black Mercedes-Benz G-Class on a motorway in daylight", focusX: "57%" } },
  { image: "/images/hero/car.jpg", alt: "A black Ford Mustang on a wet road at night",
    label: "Cars", href: "/vehicles?category=cars", focusX: "52%",
    day: { image: "/images/hero/car-day.jpg", alt: "A black Ford Mustang on a motorway in daylight", focusX: "53%" } },
  { image: "/images/hero/motorcycle.jpg", alt: "A rider on a naked sports motorcycle at night",
    label: "Motorcycles", href: "/vehicles?category=motorcycles", focusX: "48%",
    day: { image: "/images/hero/motorcycle-day.jpg", alt: "A rider on a naked sports motorcycle on a motorway in daylight", focusX: "53%" } },
  { image: "/images/hero/lorry.jpg", alt: "A Mercedes-Benz Actros pulling a container trailer at night",
    label: "Lorries & trucks", href: "/vehicles?category=lorries", focusX: "53%",
    day: { image: "/images/hero/lorry-day.jpg", alt: "A Mercedes-Benz Actros pulling a container trailer in daylight", focusX: "56%" } },
  { image: "/images/hero/bus.jpg", alt: "A black city bus on a wet road at night",
    label: "Buses", href: "/vehicles?category=buses", focusX: "54%",
    day: { image: "/images/hero/bus-day.jpg", alt: "A black city bus on a motorway in daylight", focusX: "56%" } },
];

/** The home hero's slides: one vehicle type each, linking to its search. */
export type HeroSlide = {
  image: string;
  /** What the photo shows, for screen readers. */
  alt: string;
  label: string;
  href: string;
  /** Where the vehicle's centre sits across the photo, so narrow crops keep it in view. */
  focusX: string;
};

export const HERO_SLIDES: HeroSlide[] = [
  { image: "/images/hero/suv.jpg", alt: "A black Mercedes-Benz G-Class driving through a city at night",
    label: "SUVs & Jeeps", href: "/vehicles?category=suvs", focusX: "50%" },
  { image: "/images/hero/car.jpg", alt: "A black Ford Mustang on a wet road at night",
    label: "Cars", href: "/vehicles?category=cars", focusX: "52%" },
  { image: "/images/hero/motorcycle.jpg", alt: "A rider on a naked sports motorcycle at night",
    label: "Motorcycles", href: "/vehicles?category=motorcycles", focusX: "48%" },
  { image: "/images/hero/lorry.jpg", alt: "A Mercedes-Benz Actros pulling a container trailer at night",
    label: "Lorries & trucks", href: "/vehicles?category=lorries", focusX: "53%" },
  { image: "/images/hero/bus.jpg", alt: "A black city bus on a wet road at night",
    label: "Buses", href: "/vehicles?category=buses", focusX: "54%" },
];

/** Mirrors listing-service's view records (AdViews, TaxonomyService). */

export type AdStatus =
  | "DRAFT" | "SUBMITTED" | "PAYMENT_REQUIRED" | "PENDING_REVIEW" | "ACTIVE"
  | "PAUSED" | "SOLD" | "EXPIRED" | "REJECTED" | "REMOVED";

export type FuelType = "PETROL" | "DIESEL" | "HYBRID" | "PLUGIN_HYBRID" | "ELECTRIC" | "CNG" | "LPG";
export type Transmission = "MANUAL" | "AUTOMATIC" | "TIPTRONIC" | "CVT";
export type Condition = "BRAND_NEW" | "RECONDITIONED" | "USED";
export type PhotoViewName =
  | "FRONT" | "BACK" | "LEFT" | "RIGHT" | "FRONT_ANGLE" | "REAR_ANGLE" | "INTERIOR_FRONT" | "INTERIOR_BACK"
  | "DASHBOARD" | "ENGINE" | "TRUNK" | "WHEELS" | "OTHER";
export type SortOrder = "NEWEST" | "PRICE_LOW" | "PRICE_HIGH" | "YEAR_NEWEST";

export interface Option {
  value: string;
  label: string;
}

export interface Taxonomy {
  categories: { id: number; slug: string; name: string }[];
  bodyTypes: { id: number; slug: string; name: string; categoryId: number | null }[];
  brands: { id: number; slug: string; name: string; popular: boolean }[];
  fuelTypes: Option[];
  transmissions: Option[];
  conditions: Option[];
  features: Option[];
  photoViews: Option[];
}

export interface VehicleModel {
  id: number;
  brandId: number;
  categoryId: number;
  slug: string;
  name: string;
}

export interface Photo {
  id: string;
  view: PhotoViewName;
  status: "PENDING_UPLOAD" | "PROCESSING" | "READY" | "FAILED";
  thumbUrl: string | null;
  mediumUrl: string | null;
  largeUrl: string | null;
  width: number | null;
  height: number | null;
  sortOrder: number;
}

export interface Vehicle {
  categoryId: number;
  category: string;
  brandId: number;
  brand: string;
  modelId: number;
  model: string;
  bodyTypeId: number | null;
  bodyType: string | null;
  manufactureYear: number;
  registrationYear: number | null;
  mileageKm: number | null;
  fuelType: FuelType | null;
  transmission: Transmission | null;
  condition: Condition;
  engineCc: number | null;
  color: string | null;
  features: Option[];
}

export interface StoreRef {
  id: string;
  handle: string;
  name: string;
  logoUrl: string | null;
  city: string | null;
}

export interface Seller {
  id: string;
  displayName: string;
  avatarUrl: string | null;
  city: string | null;
  memberSince: string;
  emailVerified: boolean;
}

export interface AdCard {
  id: string;
  slug: string;
  status: AdStatus;
  title: string;
  price: number;
  currency: string;
  negotiable: boolean;
  brand: string;
  model: string;
  manufactureYear: number;
  mileageKm: number | null;
  fuelType: FuelType | null;
  transmission: Transmission | null;
  condition: Condition;
  city: string;
  country: string;
  coverImageUrl: string | null;
  photoCount: number;
  likeCount: number;
  likedByMe: boolean | null;
  storeId: string | null;
  publishedAt: string | null;
}

export interface AdDetail {
  id: string;
  slug: string;
  status: AdStatus;
  title: string;
  description: string | null;
  vehicle: Vehicle;
  price: number;
  currency: string;
  negotiable: boolean;
  country: string;
  city: string;
  latitude: number | null;
  longitude: number | null;
  contactPhone: string | null;
  photos: Photo[];
  seller: Seller | null;
  ownerId: string;
  storeId: string | null;
  /** The dealer store the ad was posted for, if any. */
  store: StoreRef | null;
  likeCount: number;
  viewCount: number;
  likedByMe: boolean | null;
  publishedAt: string | null;
  soldAt: string | null;
}

export interface OwnerAd {
  id: string;
  slug: string;
  status: AdStatus;
  title: string;
  description: string | null;
  vehicle: Vehicle;
  price: number;
  currency: string;
  negotiable: boolean;
  country: string;
  city: string;
  latitude: number | null;
  longitude: number | null;
  contactPhone: string | null;
  showPhone: boolean;
  photos: Photo[];
  moderationFlags: string[];
  rejectionReason: string | null;
  pausedBySystem: boolean;
  likeCount: number;
  viewCount: number;
  createdAt: string;
  submittedAt: string | null;
  publishedAt: string | null;
  expiresAt: string | null;
  soldAt: string | null;
  storeId: string | null;
  version: number;
}

export interface Page<T> {
  items: T[];
  nextCursor: string | null;
}

export interface SaveAdInput {
  title: string;
  description?: string;
  categoryId: number;
  brandId: number;
  modelId: number;
  bodyTypeId?: number;
  manufactureYear: number;
  registrationYear?: number;
  mileageKm?: number;
  fuelType?: FuelType;
  transmission?: Transmission;
  condition: Condition;
  engineCc?: number;
  color?: string;
  features: string[];
  price: number;
  currency: string;
  negotiable: boolean;
  country: string;
  city: string;
  latitude?: number;
  longitude?: number;
  contactPhone?: string;
  showPhone: boolean;
  /** Post for a dealer store (owner or manager). Only read when creating. */
  storeId?: string;
}

export interface UploadTicket {
  photo: Photo;
  uploadUrl: string;
  headers: Record<string, string>;
  expiresAt: string;
}

export interface ModerationQueueItem {
  ad: OwnerAd;
  openReports: number;
}

export interface Report {
  id: string;
  adId: string;
  /** Title, address and status are null once the ad is deleted. */
  adTitle: string | null;
  adSlug: string | null;
  adStatus: AdStatus | null;
  reason: string;
  details: string | null;
  status: string;
  createdAt: string;
}

// ─── Auth ────────────────────────────────────────────────────────────────────
export interface User {
  id: string;
  email: string;
  role: 'BUYER' | 'SELLER' | 'ADMIN';
  status: string;
  firstName: string;
  lastName: string;
  phone?: string;
  country?: string;
  city?: string;
  address?: string;
  avatarUrl?: string;
  isEmailVerified?: boolean;
  store?: Store;
  createdAt: string;
  updatedAt: string;
}

export interface UserSettings {
  language: string;
  currency: string;
  darkMode: boolean;
  emailNotificationsEnabled: boolean;
}

export interface LoginRequest { email: string; password: string; }
export interface RegisterRequest {
  email: string; password: string;
  firstName: string; lastName: string;
  role?: 'BUYER' | 'SELLER';
  phone?: string; country?: string;
}
export interface AuthResponse { accessToken: string; refreshToken: string; user: User; }

// ─── Vehicle Reference ────────────────────────────────────────────────────────
export interface VehicleBrand { id: number; name: string; logoUrl?: string; countryOfOrigin?: string; description?: string; }
export interface VehicleModel { id: number; brandId: number; name: string; description?: string; }
export interface BodyType { id: number; name: string; iconName?: string; }
export interface AdCategory { id: number; name: string; iconName?: string; sortOrder?: number; }

// ─── Vehicle Ads ─────────────────────────────────────────────────────────────
export type AdStatus = 'DRAFT' | 'PENDING' | 'ACTIVE' | 'SOLD' | 'EXPIRED' | 'REJECTED' | 'REMOVED';
export type FuelType = 'PETROL' | 'DIESEL' | 'ELECTRIC' | 'HYBRID' | 'PLUG_IN_HYBRID' | 'LPG' | 'CNG';
export type Transmission = 'AUTOMATIC' | 'MANUAL' | 'CVT' | 'SEMI_AUTOMATIC';
export type Condition = 'NEW' | 'USED' | 'CERTIFIED_PRE_OWNED';

export interface VehicleMedia {
  id: string; adId: string; url: string;
  mediaType: string; mediaView: string; sortOrder: number;
}

export interface VehicleAd {
  id: string; ownerId: string; storeId?: string;
  title: string; description?: string;
  brandId: number; modelId: number; bodyTypeId?: number; categoryId?: number;
  brand?: VehicleBrand; model?: VehicleModel; bodyType?: BodyType; category?: AdCategory; store?: Store;
  seller?: { firstName: string; lastName: string; id: string };
  year: number; mileage?: number;
  fuelType?: FuelType; transmission?: Transmission; condition: Condition;
  price: number; currency: string;
  country: string; city?: string; latitude?: number; longitude?: number; address?: string;
  status: AdStatus;
  isBiddingEnabled: boolean; isPreorderEnabled: boolean;
  views?: number;
  media?: VehicleMedia[];
  createdAt: string; updatedAt: string;
}

export interface VehicleAdFormData {
  title: string; description?: string;
  brandId: number; modelId: number; bodyTypeId?: number; categoryId?: number;
  year: number; mileage?: number;
  fuelType?: string; transmission?: string; condition: string;
  price: number; currency: string;
  country: string; city?: string; address?: string; latitude?: number; longitude?: number;
  storeId?: string; isBiddingEnabled?: boolean; isPreorderEnabled?: boolean;
}

export interface VehicleAdLike { id: string; userId: string; adId: string; createdAt: string; }

// ─── Stores ──────────────────────────────────────────────────────────────────
export interface StoreMedia {
  id: string; storeId: string; url: string;
  mediaType: string; mediaView: string; sortOrder: number;
}

export interface StorePageConfig {
  storeId: string;
  faviconUrl?: string; logoUrl?: string; bannerUrl?: string; thumbnailUrl?: string;
  metaTitle?: string; metaDescription?: string;
  primaryColor?: string; heroText?: string;
  themeName?: string; themeVersion?: string;
  colors?: Record<string, string>;
  buttons?: Record<string, string>;
  typography?: Record<string, string>;
  layout?: Record<string, unknown>;
  pages?: Record<string, unknown>;
  sections?: unknown[];
  customCss?: string; customJs?: string;
}

export interface Store {
  id: string; ownerId: string;
  name: string; slug: string; description?: string;
  country: string; city?: string;
  latitude?: number; longitude?: number; address?: string;
  status: string; views?: number;
  website?: string; phone?: string;
  media?: StoreMedia[]; pageConfig?: StorePageConfig;
  owner?: { id: string; firstName: string; lastName: string };
  createdAt: string; updatedAt: string;
}

// ─── Conversations & Chat ─────────────────────────────────────────────────────
export interface Conversation {
  id: string; adId?: string; orderRequestId?: string;
  buyerId: string; sellerId: string;
  lastMessage?: string; lastMessageAt?: string;
  buyerUnread: number; sellerUnread: number;
  ad?: Pick<VehicleAd, 'id' | 'title' | 'price' | 'currency'>;
  otherUser?: Pick<User, 'id' | 'firstName' | 'lastName' | 'avatarUrl'>;
  createdAt: string;
}

export interface Message {
  id: string; conversationId: string; senderId: string;
  content: string; messageType: string; attachmentUrl?: string;
  isRead: boolean; createdAt: string;
}

// ─── Order Requests ───────────────────────────────────────────────────────────
export interface OrderRequest {
  id: string; userId: string;
  categoryId?: number; brandId?: number; modelId?: number;
  yearMin?: number; yearMax?: number;
  budgetMin?: number; budgetMax?: number; currency?: string;
  country?: string; city?: string; latitude?: number; longitude?: number;
  description?: string; status: string;
  brand?: VehicleBrand; model?: VehicleModel; category?: AdCategory;
  createdAt: string; updatedAt: string;
}

export interface OrderMatch {
  id: string; orderRequestId: string; adId: string; matchScore?: number;
  notified: boolean; createdAt: string;
  ad?: VehicleAd;
}

// ─── Preorders ────────────────────────────────────────────────────────────────
export type PreorderStatus = 'NEW' | 'PENDING' | 'CONTACTED' | 'ACCEPTED' | 'REJECTED' | 'CANCELLED';

export interface Preorder {
  id: string; adId: string;
  customerId?: string; customerName?: string; customerEmail?: string; customerPhone?: string;
  buyer?: { id: string; firstName: string; lastName: string; email: string };
  message?: string; budgetMin?: number; budgetMax?: number; currency?: string;
  note?: string; notes?: string; availableFrom?: string;
  depositAmount?: number; depositCurrency?: string; paymentId?: string;
  status: PreorderStatus;
  ad?: Pick<VehicleAd, 'id' | 'title' | 'price' | 'currency'>;
  vehicleAd?: VehicleAd & { seller?: { id: string; firstName: string; lastName: string } };
  createdAt: string; updatedAt: string;
}

export interface PreorderMessage {
  id: string; preorderId: string; senderUserId: string; senderId?: string;
  message: string; content?: string; createdAt: string;
  sender?: Pick<User, 'id' | 'firstName' | 'lastName' | 'avatarUrl'>;
}

// ─── Garage ───────────────────────────────────────────────────────────────────
export interface GarageItem {
  id: string; userId: string;
  brandId?: number; modelId?: number; year?: number; mileage?: number;
  color?: string; vin?: string; notes?: string;
  estimatedPrice?: number; currency?: string; lastEstimatedAt?: string;
  brand?: VehicleBrand; model?: VehicleModel;
  createdAt: string;
}

// ─── Bidding ──────────────────────────────────────────────────────────────────
export interface BiddingEvent {
  id: string; adId: string; sellerId: string;
  startPrice: number; reservePrice?: number; minIncrement: number; currency: string;
  startTime: string; endTime: string;
  status: 'SCHEDULED' | 'RUNNING' | 'ENDED' | 'CANCELLED';
  winnerId?: string; winningBid?: number;
  createdAt: string; updatedAt: string;
}

export interface Bid {
  id: string; eventId: string; bidderId: string;
  amount: number; createdAt: string;
  bidder?: Pick<User, 'id' | 'firstName' | 'lastName'>;
}

// ─── Blog ─────────────────────────────────────────────────────────────────────
export interface BlogTag { id: number; name: string; slug: string; }

export interface BlogPost {
  id: string; authorId?: string;
  title: string; slug: string; excerpt?: string; content: string;
  coverImageUrl?: string; status: 'DRAFT' | 'PUBLISHED';
  publishedAt?: string; views?: number;
  tags?: BlogTag[];
  author?: Pick<User, 'id' | 'firstName' | 'lastName' | 'avatarUrl'>;
  createdAt: string; updatedAt: string;
}

// ─── Notifications ────────────────────────────────────────────────────────────
export interface Notification {
  id: string; userId: string; type: string;
  title?: string; message?: string; data?: Record<string, unknown>;
  actionUrl?: string; isRead: boolean; createdAt: string;
}

// ─── Payments ─────────────────────────────────────────────────────────────────
export type PaymentPurpose = 'EXTRA_AD_SLOT' | 'STORE_SUBSCRIPTION' | 'AD_BOOST' | 'PREORDER_DEPOSIT';
export type PaymentStatus = 'PENDING' | 'COMPLETED' | 'FAILED' | 'REFUNDED';

export interface Payment {
  id: string; userId: string; purpose: PaymentPurpose; referenceId?: string;
  amount: number; currency: string; gateway: string; gatewayPaymentId?: string;
  status: PaymentStatus; createdAt: string; updatedAt: string;
}

export interface PricingRule {
  id: number; country: string; categoryId: number;
  month: string; basePrice: number; extraAdPrice: number;
  storeSubscriptionPrice: number; currency: string;
}

// ─── Shared ──────────────────────────────────────────────────────────────────
export interface PaginatedResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
}

export interface ApiError {
  message: string;
  status: number;
  errors?: Record<string, string[]>;
}

export interface DashboardStats {
  totalAds: number; activeAds: number;
  totalViews: number; totalLikes: number;
  totalMessages: number; totalPreorders: number;
  pendingPreorders: number;
}

export interface SearchFilters {
  q?: string; country?: string; city?: string;
  categoryId?: number; brandId?: number; modelId?: number;
  bodyTypeId?: number; yearMin?: number; yearMax?: number;
  priceMin?: number; priceMax?: number;
  fuelType?: string; transmission?: string; condition?: string;
  sort?: 'latest' | 'price_asc' | 'price_desc' | 'most_viewed';
  page?: number; size?: number;
}

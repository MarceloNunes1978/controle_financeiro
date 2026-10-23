import {
  Bike,
  Car,
  CarTaxiFront,
  CircleEllipsis,
  CirclePlus,
  Dumbbell,
  Fuel,
  Gift,
  GraduationCap,
  HeartPulse,
  House,
  Landmark,
  PartyPopper,
  PawPrint,
  Plane,
  Repeat,
  ShoppingBag,
  ShoppingCart,
  Shirt,
  Smartphone,
  SquareParking,
  Tag,
  TrendingUp,
  Undo2,
  Utensils,
  UtensilsCrossed,
  Wallet,
  Zap,
  type LucideIcon,
} from "lucide-react";
import { cn } from "@/lib/utils";

/** Icones disponiveis para categorias (nomes iguais aos do seed no backend). */
export const CATEGORY_ICONS: Record<string, LucideIcon> = {
  utensils: Utensils,
  "utensils-crossed": UtensilsCrossed,
  "shopping-cart": ShoppingCart,
  bike: Bike,
  car: Car,
  fuel: Fuel,
  "car-taxi-front": CarTaxiFront,
  "square-parking": SquareParking,
  house: House,
  zap: Zap,
  "heart-pulse": HeartPulse,
  dumbbell: Dumbbell,
  "party-popper": PartyPopper,
  plane: Plane,
  "graduation-cap": GraduationCap,
  repeat: Repeat,
  smartphone: Smartphone,
  "shopping-bag": ShoppingBag,
  shirt: Shirt,
  gift: Gift,
  "paw-print": PawPrint,
  landmark: Landmark,
  wallet: Wallet,
  "trending-up": TrendingUp,
  "undo-2": Undo2,
  "circle-plus": CirclePlus,
  "circle-ellipsis": CircleEllipsis,
  tag: Tag,
};

export function CategoryIcon({
  icon,
  color,
  className,
  size = "md",
}: {
  icon: string;
  color: string;
  className?: string;
  size?: "sm" | "md";
}) {
  const Icon = CATEGORY_ICONS[icon] ?? Tag;
  return (
    <span
      className={cn(
        "inline-flex shrink-0 items-center justify-center rounded-xl",
        size === "sm" ? "size-7" : "size-9",
        className,
      )}
      style={{ backgroundColor: `${color}24`, color }}
      aria-hidden="true"
    >
      <Icon className={size === "sm" ? "size-3.5" : "size-[18px]"} />
    </span>
  );
}

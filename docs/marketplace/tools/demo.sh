#!/bin/bash
# Creates the demo project of the captures: an invented TypeScript shop with a finished feature
# (checkout), one that is half done (orders) and the templates its team shares.
#   demo.sh TARGET
set -euo pipefail
P=$1
rm -rf "$P"
mkdir -p "$P/src/checkout/domain" "$P/src/orders/application/service" "$P/src/orders/domain/model" "$P/.idea"
cat > "$P/package.json" <<'EOF'
{
  "name": "storefront",
  "version": "1.4.0",
  "private": true,
  "type": "module"
}
EOF
cat > "$P/src/checkout/domain/cart.ts" <<'EOF'
export class Cart {
  readonly items = new Map<string, number>();
}
EOF
cat > "$P/src/orders/domain/model/order.ts" <<'EOF'
export type OrderStatus = "pending" | "paid" | "shipped";

export interface OrderLine {
  sku: string;
  quantity: number;
  unitPrice: number;
}

export class Order {
  private status: OrderStatus = "pending";

  constructor(
    readonly id: string,
    readonly lines: OrderLine[],
  ) {}

  get total(): number {
    return this.lines.reduce(
      (sum, line) => sum + line.quantity * line.unitPrice,
      0,
    );
  }

  pay(): void {
    if (this.status !== "pending") {
      throw new Error(`Order ${this.id} is already ${this.status}`);
    }
    this.status = "paid";
  }
}
EOF
cat > "$P/src/orders/application/service/place-order.ts" <<'EOF'
import { Order, type OrderLine } from "../../domain/model/order";

export function placeOrder(lines: OrderLine[]): Order {
  return new Order(crypto.randomUUID(), lines);
}
EOF
cat > "$P/.structura.json" <<'EOF'
{
  "schemaVersion": 1,
  "templates": [
    {
      "id": "storefront-feature",
      "name": "Storefront Feature",
      "description": "How we structure a feature",
      "icon": "folders",
      "options": [
        { "id": "tests", "label": "Add a tests folder" }
      ],
      "folders": [
        { "name": "api", "children": [{ "name": "dto" }] },
        { "name": "domain" },
        { "name": "ui", "children": [{ "name": "components" }] },
        { "name": "tests", "onlyIf": "tests" }
      ]
    }
  ]
}
EOF

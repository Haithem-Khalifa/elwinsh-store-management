/**
 * Client-Side POS Terminal Controller
 *
 * Responsibilities:
 * 1. Instant product grid filtering by name, brand, category, or SKU (supports Enter-to-scan).
 * 2. Live cart state (add, +/- quantity capped by branch stock, optional serial/IMEI inputs).
 * 3. Live subtotal, VAT (`taxRate`), and grand total preview (re-verified server-side on submit).
 * 4. Debounced customer autocomplete via `GET /pos/api/customers/search`.
 * 5. Authenticated JSON checkout via `POST /pos/api/checkout` with Spring Security CSRF headers.
 */
(() => {
  // Read server-provided configuration from data attributes (avoids mixing Thymeleaf into JS)
  const configEl = document.getElementById("posConfig");
  if (!configEl) return;

  const ACTIVE_BRANCH_ID = Number(configEl.dataset.branchId);
  const TAX_RATE = parseFloat(configEl.dataset.taxRate) || 0;

  // Spring Security CSRF token + header name injected into <meta> tags in pos/index.html.
  // REQUIRED on every POST/PUT/DELETE fetch() call, otherwise Spring blocks the request with 403!
  const CSRF_TOKEN = document.querySelector('meta[name="_csrf"]')?.content;
  const CSRF_HEADER = document.querySelector(
    'meta[name="_csrf_header"]',
  )?.content;

  // In-memory cart: Map<productId, { productId, sku, name, price, maxStock, warrantyMonths, quantity, serialNumbers[] }>
  const cart = new Map();

  // DOM references
  const searchInput = document.getElementById("posSearch");
  const categoryFilter = document.getElementById("posCategoryFilter");
  const tiles = Array.from(document.querySelectorAll(".pos-tile"));
  const cartContainer = document.getElementById("cartItemsContainer");
  const cartCountBadge = document.getElementById("cartCountBadge");
  const subtotalEl = document.getElementById("summarySubtotal");
  const taxEl = document.getElementById("summaryTax");
  const totalEl = document.getElementById("summaryTotal");
  const alertBanner = document.getElementById("posAlert");
  const checkoutBtn = document.getElementById("checkoutBtn");
  const clearCartBtn = document.getElementById("clearCartBtn");

  const customerPhoneInput = document.getElementById("customerPhone");
  const customerNameInput = document.getElementById("customerName");
  const customerEmailInput = document.getElementById("customerEmail");
  const customerSuggestions = document.getElementById("customerSuggestions");
  const paymentMethodSelect = document.getElementById("paymentMethod");

  // --- Helper: format money consistently (e.g., 18,500.00 EGP) ---
  function formatMoney(amount) {
    return (
      amount.toLocaleString("en-US", {
        minimumFractionDigits: 2,
        maximumFractionDigits: 2,
      }) + " EGP"
    );
  }

  // --- Helper: escape HTML so product/customer text cannot break DOM markup ---
  function escapeHtml(str) {
    return String(str)
      .replaceAll("&", "&amp;")
      .replaceAll("<", "&lt;")
      .replaceAll(">", "&gt;")
      .replaceAll('"', "&quot;");
  }

  function showAlert(message, type = "error") {
    alertBanner.textContent = message;
    alertBanner.className = "alert-banner " + type;
  }

  function clearAlert() {
    alertBanner.textContent = "";
    alertBanner.className = "alert-banner";
  }

  // =========================================================
  // 1. Product Tile Filtering & Barcode/SKU Enter-to-Add
  // =========================================================
  function filterProducts() {
    const term = searchInput.value.trim().toLowerCase();
    const selectedCat = categoryFilter.value;

    tiles.forEach((tile) => {
      const name = tile.dataset.name.toLowerCase();
      const sku = tile.dataset.sku.toLowerCase();
      const brand = tile.dataset.brand.toLowerCase();
      const cat = tile.dataset.category;

      const matchesText =
        !term ||
        name.includes(term) ||
        sku.includes(term) ||
        brand.includes(term);
      const matchesCat = !selectedCat || cat === selectedCat;

      tile.style.display = matchesText && matchesCat ? "flex" : "none";
    });
  }

  searchInput.addEventListener("input", filterProducts);
  categoryFilter.addEventListener("change", filterProducts);

  // Barcode scanner shortcut: pressing Enter in the search box adds an exact SKU match
  // (or the single remaining visible in-stock tile) and resets the input for the next scan.
  searchInput.addEventListener("keydown", (e) => {
    if (e.key !== "Enter") return;
    e.preventDefault();

    const term = searchInput.value.trim().toLowerCase();
    if (!term) return;

    const exactSkuTile = tiles.find(
      (t) =>
        t.dataset.sku.toLowerCase() === term && Number(t.dataset.stock) > 0,
    );
    if (exactSkuTile) {
      addTileToCart(exactSkuTile);
      searchInput.value = "";
      filterProducts();
      return;
    }

    const visibleInStock = tiles.filter(
      (t) => t.style.display !== "none" && Number(t.dataset.stock) > 0,
    );
    if (visibleInStock.length === 1) {
      addTileToCart(visibleInStock[0]);
      searchInput.value = "";
      filterProducts();
    }
  });

  // Attach click handler to every product tile
  tiles.forEach((tile) => {
    tile.addEventListener("click", () => addTileToCart(tile));
  });

  // =========================================================
  // 2. Cart State Operations
  // =========================================================
  function addTileToCart(tile) {
    clearAlert();
    const productId = Number(tile.dataset.id);
    const maxStock = Number(tile.dataset.stock);

    if (maxStock <= 0) {
      showAlert("This product is currently out of stock in this branch.");
      return;
    }

    if (cart.has(productId)) {
      const existing = cart.get(productId);
      if (existing.quantity >= maxStock) {
        showAlert(
          `Only ${maxStock} unit(s) available in stock for ${existing.name}.`,
        );
        return;
      }
      existing.quantity += 1;
      if (existing.warrantyMonths > 0) {
        existing.serialNumbers.push("");
      }
    } else {
      const warrantyMonths = Number(tile.dataset.warranty) || 0;
      cart.set(productId, {
        productId,
        sku: tile.dataset.sku,
        name: tile.dataset.name,
        price: parseFloat(tile.dataset.price),
        maxStock,
        warrantyMonths,
        quantity: 1,
        // Pre-allocate 1 empty serial slot if this product carries a warranty
        serialNumbers: warrantyMonths > 0 ? [""] : [],
      });
    }

    renderCart();
  }

  function changeQty(productId, delta) {
    clearAlert();
    const item = cart.get(productId);
    if (!item) return;

    const nextQty = item.quantity + delta;
    if (nextQty <= 0) {
      cart.delete(productId);
    } else if (nextQty > item.maxStock) {
      showAlert(
        `Maximum available stock reached (${item.maxStock}) for ${item.name}.`,
      );
      return;
    } else {
      item.quantity = nextQty;
      // Resize the serial number input array to match the new quantity
      if (item.warrantyMonths > 0) {
        while (item.serialNumbers.length < nextQty) item.serialNumbers.push("");
        if (item.serialNumbers.length > nextQty)
          item.serialNumbers.length = nextQty;
      }
    }

    renderCart();
  }

  clearCartBtn.addEventListener("click", () => {
    cart.clear();
    clearAlert();
    renderCart();
  });

  // =========================================================
  // 3. Render Cart & Live Totals Preview
  // =========================================================
  function renderCart() {
    let totalUnits = 0;
    let subtotal = 0;

    if (cart.size === 0) {
      cartContainer.innerHTML = `<div class="cart-empty">Click any product on the left or scan a SKU to start a sale.</div>`;
      cartCountBadge.textContent = "0 items";
      subtotalEl.textContent = formatMoney(0);
      taxEl.textContent = formatMoney(0);
      totalEl.textContent = formatMoney(0);
      checkoutBtn.disabled = true;
      return;
    }

    const htmlParts = [];
    cart.forEach((item) => {
      totalUnits += item.quantity;
      const lineTotal = item.price * item.quantity;
      subtotal += lineTotal;

      // Render optional Serial/IMEI inputs for warranted products (phones, watches, earbuds, chargers)
      let serialHtml = "";
      if (item.warrantyMonths > 0) {
        const inputs = item.serialNumbers
          .map(
            (sn, idx) => `
                    <input type="text"
                           class="serial-input"
                           data-product-id="${item.productId}"
                           data-serial-idx="${idx}"
                           value="${escapeHtml(sn)}"
                           placeholder="Unit #${idx + 1} Serial / IMEI (optional for ${item.warrantyMonths}m warranty)">
                `,
          )
          .join("");

        serialHtml = `
                    <div class="serial-list">
                        <label>Warranty Serial / IMEI (${item.warrantyMonths} months):</label>
                        ${inputs}
                    </div>
                `;
      }

      htmlParts.push(`
                <div class="cart-row">
                    <div class="cart-row-top">
                        <div class="cart-row-title">${escapeHtml(item.name)}</div>
                        <button type="button" class="btn btn-danger-soft" data-remove="${item.productId}">&times;</button>
                    </div>
                    <div class="cart-row-controls">
                        <div class="qty-box">
                            <button type="button" class="qty-btn" data-dec="${item.productId}">-</button>
                            <strong>${item.quantity}</strong>
                            <button type="button" class="qty-btn" data-inc="${item.productId}">+</button>
                            <span style="font-size:0.78rem; color:#64748b;">&times; ${formatMoney(item.price)}</span>
                        </div>
                        <strong>${formatMoney(lineTotal)}</strong>
                    </div>
                    ${serialHtml}
                </div>
            `);
    });

    cartContainer.innerHTML = htmlParts.join("");
    cartCountBadge.textContent = `${totalUnits} item${totalUnits === 1 ? "" : "s"}`;

    const taxAmount = subtotal * (TAX_RATE / 100);
    const grandTotal = subtotal + taxAmount;

    subtotalEl.textContent = formatMoney(subtotal);
    taxEl.textContent = formatMoney(taxAmount);
    totalEl.textContent = formatMoney(grandTotal);
    checkoutBtn.disabled = false;
  }

  // Event delegation on cartContainer handles dynamically rendered +/-/remove buttons & serial inputs
  cartContainer.addEventListener("click", (e) => {
    const inc = e.target.dataset.inc;
    const dec = e.target.dataset.dec;
    const rem = e.target.dataset.remove;

    if (inc) changeQty(Number(inc), 1);
    if (dec) changeQty(Number(dec), -1);
    if (rem) {
      cart.delete(Number(rem));
      renderCart();
    }
  });

  cartContainer.addEventListener("input", (e) => {
    if (!e.target.classList.contains("serial-input")) return;
    const productId = Number(e.target.dataset.productId);
    const idx = Number(e.target.dataset.serialIdx);
    const item = cart.get(productId);
    if (item) {
      item.serialNumbers[idx] = e.target.value;
    }
  });

  // =========================================================
  // 4. Debounced Returning Customer Autocomplete
  // =========================================================
  let searchTimer = null;

  customerPhoneInput.addEventListener("input", () => {
    clearTimeout(searchTimer);
    const q = customerPhoneInput.value.trim();
    if (q.length < 3) {
      customerSuggestions.style.display = "none";
      return;
    }

    // Wait 250ms after the cashier stops typing so we don't fire a DB query on every single keystroke
    searchTimer = setTimeout(async () => {
      try {
        const res = await fetch(
          `/pos/api/customers/search?q=${encodeURIComponent(q)}`,
        );
        if (!res.ok) return;
        const matches = await res.json();

        if (!matches.length) {
          customerSuggestions.style.display = "none";
          return;
        }

        customerSuggestions.innerHTML = matches
          .map(
            (c) => `
                    <div class="autocomplete-item"
                         data-name="${escapeHtml(c.fullName)}"
                         data-phone="${escapeHtml(c.phone)}"
                         data-email="${escapeHtml(c.email)}">
                        <strong>${escapeHtml(c.fullName)}</strong> &mdash; ${escapeHtml(c.phone)}
                    </div>
                `,
          )
          .join("");
        customerSuggestions.style.display = "block";
      } catch (_) {
        customerSuggestions.style.display = "none";
      }
    }, 250);
  });

  customerSuggestions.addEventListener("click", (e) => {
    const item = e.target.closest(".autocomplete-item");
    if (!item) return;
    customerNameInput.value = item.dataset.name;
    customerPhoneInput.value = item.dataset.phone;
    customerEmailInput.value = item.dataset.email;
    customerSuggestions.style.display = "none";
  });

  document.addEventListener("click", (e) => {
    if (!e.target.closest(".autocomplete-wrap")) {
      customerSuggestions.style.display = "none";
    }
  });

  // =========================================================
  // 5. Submit Checkout JSON to Spring Boot (`POST /pos/api/checkout`)
  // =========================================================
  checkoutBtn.addEventListener("click", async () => {
    clearAlert();
    if (cart.size === 0) return;

    // Build payload matching `PosCheckoutRequest.java`
    const payload = {
      branchId: ACTIVE_BRANCH_ID,
      customerPhone: customerPhoneInput.value.trim(),
      customerName: customerNameInput.value.trim(),
      customerEmail: customerEmailInput.value.trim(),
      paymentMethod: paymentMethodSelect.value,
      items: Array.from(cart.values()).map((item) => ({
        productId: item.productId,
        quantity: item.quantity,
        serialNumbers: item.serialNumbers
          .map((s) => s.trim())
          .filter((s) => s.length > 0),
      })),
    };

    checkoutBtn.disabled = true;
    checkoutBtn.textContent = "Processing Sale...";

    try {
      const headers = { "Content-Type": "application/json" };
      if (CSRF_HEADER && CSRF_TOKEN) {
        headers[CSRF_HEADER] = CSRF_TOKEN;
      }

      const response = await fetch("/pos/api/checkout", {
        method: "POST",
        headers,
        body: JSON.stringify(payload),
      });

      const data = await response.json();

      if (!response.ok || !data.success) {
        showAlert(data.message || "Checkout failed. Please review your cart.");
        checkoutBtn.disabled = false;
        checkoutBtn.textContent = "Complete Sale & Print Receipt";
        return;
      }

      // Redirect straight to the printable invoice page
      window.location.href = data.receiptUrl;
    } catch (err) {
      showAlert("Network error while completing sale. Please try again.");
      checkoutBtn.disabled = false;
      checkoutBtn.textContent = "Complete Sale & Print Receipt";
    }
  });

  // Initial render
  renderCart();
})();

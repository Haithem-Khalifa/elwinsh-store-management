/**
 * Client-Side Repair Desk Helper (`new.html` & `detail.html`)
 *
 * Responsibilities:
 * 1. Returning customer autocomplete on the New Repair intake form (`/pos/repairs/api/customers/search`).
 * 2. Live Barcode/Serial Warranty Lookup (`/pos/repairs/api/warranty-lookup?serial=...`):
 *    - Auto-fills customer phone, full name, email, and device model when a valid warranty is found,
 *      then moves focus straight to the issue description box so staff only type the fault.
 *    - On the workbench (`detail.html`), automatically enables 100% warranty coverage when verified.
 * 3. Live Repair Fee & 100% Warranty Coverage sync (`detail.html`):
 *    - While "100% Covered by Warranty" is checked, typing Repair Fee automatically sets
 *      Warranty Discount = Repair Fee and keeps Final Amount Due at 0.00 EGP.
 *    - Unchecking unlocks Warranty Discount for partial or excluded warranty repairs.
 */
(() => {
  function escapeHtml(str) {
    return String(str ?? "")
      .replaceAll("&", "&amp;")
      .replaceAll("<", "&lt;")
      .replaceAll(">", "&gt;")
      .replaceAll('"', "&quot;");
  }

  // Safe lookup helper: matches by explicit ID first, falling back to input `name` attribute
  function findInput(id, name) {
    return (
      document.getElementById(id) ||
      (name ? document.querySelector(`[name="${name}"]`) : null)
    );
  }

  function initRepairDesk() {
    // =========================================================
    // 1. Returning Customer Autocomplete (New Ticket Page)
    // =========================================================
    const phoneInput = findInput("repairCustomerPhone", "customerPhone");
    const nameInput = findInput("repairCustomerName", "customerName");
    const emailInput = findInput("repairCustomerEmail", "customerEmail");
    const deviceModelInput = findInput("deviceModelInput", "deviceModel");
    const issueInput = findInput("issueDescription", "issueDescription");
    const suggestionsBox = document.getElementById("repairCustomerSuggestions");

    if (phoneInput && suggestionsBox) {
      let timer = null;

      phoneInput.addEventListener("input", () => {
        clearTimeout(timer);
        const q = phoneInput.value.trim();
        if (q.length < 3) {
          suggestionsBox.style.display = "none";
          return;
        }

        // Debounce 250ms so we don't fire an HTTP request on every keystroke
        timer = setTimeout(async () => {
          try {
            const res = await fetch(
              `/pos/repairs/api/customers/search?q=${encodeURIComponent(q)}`,
              {
                headers: { Accept: "application/json" },
              },
            );
            if (!res.ok) return;
            const matches = await res.json();

            if (!matches.length) {
              suggestionsBox.style.display = "none";
              return;
            }

            suggestionsBox.innerHTML = matches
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
            suggestionsBox.style.display = "block";
          } catch (err) {
            console.error("Customer search failed:", err);
            suggestionsBox.style.display = "none";
          }
        }, 250);
      });

      suggestionsBox.addEventListener("click", (e) => {
        const item = e.target.closest(".autocomplete-item");
        if (!item) return;
        if (nameInput) nameInput.value = item.dataset.name;
        phoneInput.value = item.dataset.phone;
        if (emailInput) emailInput.value = item.dataset.email;
        suggestionsBox.style.display = "none";
      });

      document.addEventListener("click", (e) => {
        if (!e.target.closest(".autocomplete-wrap")) {
          suggestionsBox.style.display = "none";
        }
      });
    }

    // =========================================================
    // 2. Live Fee & 100% Warranty Coverage Sync (Detail Workbench)
    // =========================================================
    const feeInput = findInput("repairFeeInput", "repairFee");
    const discountInput = findInput(
      "warrantyDiscountInput",
      "warrantyDiscount",
    );
    const previewFinalEl = document.getElementById("previewFinalAmount");
    const fullCoverageWrapper = document.getElementById("fullCoverageWrapper");
    const fullCoverageCheckbox = document.getElementById(
      "fullCoverageCheckbox",
    );

    function syncWarrantyCoverage() {
      if (!feeInput || !discountInput || !previewFinalEl) return;

      const fee = Math.max(0, parseFloat(feeInput.value) || 0);
      const isWarrantyVisible =
        fullCoverageWrapper && fullCoverageWrapper.style.display !== "none";
      const isFullCovered = Boolean(
        isWarrantyVisible &&
        fullCoverageCheckbox &&
        fullCoverageCheckbox.checked,
      );

      if (isFullCovered) {
        // Auto-fill discount = repairFee so technician never types it twice
        discountInput.value = fee.toFixed(2);
        discountInput.readOnly = true;
        discountInput.style.backgroundColor = "#f1f5f9";
      } else if (!isWarrantyVisible) {
        // No valid warranty -> lock discount at 0.00
        discountInput.value = "0.00";
        discountInput.readOnly = true;
        discountInput.style.backgroundColor = "#f1f5f9";
      } else {
        // Valid warranty, unchecked -> allow custom partial coverage discount
        discountInput.readOnly = false;
        discountInput.style.backgroundColor = "#ffffff";
      }

      const discount = Math.max(0, parseFloat(discountInput.value) || 0);
      const finalVal = Math.max(0, fee - discount);
      previewFinalEl.textContent =
        finalVal.toLocaleString("en-US", {
          minimumFractionDigits: 2,
          maximumFractionDigits: 2,
        }) + " EGP";
    }

    if (feeInput && discountInput) {
      feeInput.addEventListener("input", syncWarrantyCoverage);
      discountInput.addEventListener("input", syncWarrantyCoverage);
      if (fullCoverageCheckbox) {
        fullCoverageCheckbox.addEventListener("change", () => {
          // When switching off 100% coverage, focus discount input so staff can adjust it immediately
          syncWarrantyCoverage();
          if (!fullCoverageCheckbox.checked) {
            discountInput.focus();
            discountInput.select();
          }
        });
      }
      syncWarrantyCoverage();
    }

    // =========================================================
    // 3. Live Barcode / Serial Warranty Verification
    // =========================================================
    const serialInput = findInput("serialNumberInput", "serialNumber");
    const verifyBtn = document.getElementById("verifyWarrantyBtn");
    const warrantyResultBox = document.getElementById("warrantyResultBox");

    async function verifyWarranty() {
      if (!serialInput || !warrantyResultBox) return;

      const serial = serialInput.value.trim();
      if (!serial) {
        warrantyResultBox.className = "warranty-result-box neutral";
        warrantyResultBox.textContent =
          "Enter or scan a device serial number / IMEI first.";
        return;
      }

      warrantyResultBox.className = "warranty-result-box neutral";
      warrantyResultBox.textContent = "Checking El Winsh warranty registry...";

      try {
        const res = await fetch(
          `/pos/repairs/api/warranty-lookup?serial=${encodeURIComponent(serial)}`,
          {
            headers: { Accept: "application/json" },
          },
        );

        // Detect HTTP errors or unexpected HTML redirects (e.g., expired session -> /login)
        if (!res.ok) {
          throw new Error(`Server returned HTTP ${res.status}`);
        }
        const contentType = res.headers.get("content-type") || "";
        if (!contentType.includes("application/json")) {
          throw new Error(
            "Session expired or unexpected response. Please refresh and log in again.",
          );
        }

        const data = await res.json();

        if (data.found && data.valid) {
          warrantyResultBox.className = "warranty-result-box valid";
          warrantyResultBox.innerHTML = `
                        <strong>ACTIVE WARRANTY VERIFIED</strong><br>
                        Device: <strong>${escapeHtml(data.productName)}</strong> &bull;
                        Owner: <strong>${escapeHtml(data.customerName)}</strong> (${escapeHtml(data.customerPhone)})<br>
                        Valid Until: <strong>${escapeHtml(data.endDate)}</strong>
                    `;

          // Always auto-fill stored customer & device data on the intake form
          // so staff only need to type the reported issue
          if (phoneInput) phoneInput.value = data.customerPhone || "";
          if (nameInput) nameInput.value = data.customerName || "";
          if (emailInput) emailInput.value = data.customerEmail || "";
          if (deviceModelInput) deviceModelInput.value = data.productName || "";

          // Move cursor straight into the Issue Description box on the intake form
          if (phoneInput && issueInput) {
            issueInput.focus();
          }

          // On the workbench (`detail.html`), reveal & auto-check 100% warranty coverage immediately
          if (fullCoverageWrapper && fullCoverageCheckbox) {
            fullCoverageWrapper.style.display = "block";
            fullCoverageCheckbox.checked = true;
            syncWarrantyCoverage();
          }
        } else if (data.found && !data.valid) {
          warrantyResultBox.className = "warranty-result-box invalid";
          warrantyResultBox.innerHTML = `
                        <strong>WARRANTY ${escapeHtml(data.status)}</strong><br>
                        Device: ${escapeHtml(data.productName)} &bull; Ended: ${escapeHtml(data.endDate)}<br>
                        Standard out-of-warranty repair fee applies.
                    `;
          if (fullCoverageWrapper && fullCoverageCheckbox) {
            fullCoverageWrapper.style.display = "none";
            fullCoverageCheckbox.checked = false;
            syncWarrantyCoverage();
          }
        } else {
          warrantyResultBox.className = "warranty-result-box invalid";
          warrantyResultBox.textContent =
            data.message ||
            "No El Winsh warranty record found for this serial.";
          if (fullCoverageWrapper && fullCoverageCheckbox) {
            fullCoverageWrapper.style.display = "none";
            fullCoverageCheckbox.checked = false;
            syncWarrantyCoverage();
          }
        }
      } catch (err) {
        console.error("Warranty verification error:", err);
        warrantyResultBox.className = "warranty-result-box invalid";
        warrantyResultBox.textContent = `Could not verify warranty (${err.message}).`;
      }
    }

    if (verifyBtn) {
      verifyBtn.addEventListener("click", verifyWarranty);
    }

    // Barcode scanners emit Enter after scanning — intercept Enter to verify instead of submitting early
    if (serialInput && verifyBtn) {
      serialInput.addEventListener("keydown", (e) => {
        if (e.key === "Enter") {
          e.preventDefault();
          verifyWarranty();
        }
      });
    }
  }

  // Run safely whether the script executes before or after DOMContentLoaded
  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", initRepairDesk);
  } else {
    initRepairDesk();
  }
})();

/**
 * DuitKu Shared Prototype Engine
 * Manages unified state (user profile, transactions, budgets, wallets),
 * responsive shell rendering (desktop sidebar, header, mobile bottom nav),
 * formatting helpers, and toast notifications.
 */
(function (global) {
  const STORAGE_KEY = "duitku_prototype_state_v1";

  const DEFAULT_STATE = {
    user: {
      name: "Nabila Putri Utami",
      shortName: "Nabila",
      role: "Mahasiswa Tingkat 2",
      status: "Online / Sinkron",
      walletsConnected: 3
    },
    transactions: [
      {
        id: "tx-101",
        title: "Honor Desain UI Project",
        merchant: "Transfer Bank BCA",
        category: "Freelance",
        type: "income",
        amount: 750000,
        wallet: "Bank BCA",
        date: "2026-11-26",
        time: "09:15",
        icon: "payments"
      },
      {
        id: "tx-102",
        title: "Makan Siang Kantin Teknik",
        merchant: "QRIS GoPay",
        category: "Makanan",
        type: "expense",
        amount: 25000,
        wallet: "GoPay e-Wallet",
        date: "2026-11-26",
        time: "12:40",
        icon: "restaurant"
      },
      {
        id: "tx-103",
        title: "Gojek Kampus UI Depok",
        merchant: "Kos Putri Aster → Gedung Kuliah",
        category: "Transport",
        type: "expense",
        amount: 14000,
        wallet: "GoPay e-Wallet",
        date: "2026-11-26",
        time: "08:15",
        icon: "two_wheeler"
      },
      {
        id: "tx-104",
        title: "Diktat Statistik Semester 3",
        merchant: "Percetakan Berkah Kampus",
        category: "Pendidikan",
        type: "expense",
        amount: 60000,
        wallet: "Tunai Dompet Utama",
        date: "2026-11-25",
        time: "14:10",
        icon: "menu_book"
      },
      {
        id: "tx-105",
        title: "Kopi Susu Tuku Gula Aren",
        merchant: "Tuku Cabang Margonda",
        category: "Hiburan",
        type: "expense",
        amount: 20000,
        wallet: "QRIS BCA Digital",
        date: "2026-11-25",
        time: "15:40",
        icon: "local_cafe"
      },
      {
        id: "tx-106",
        title: "Top up Kartu Multi Trip KRL",
        merchant: "Stasiun UI Depok",
        category: "Transport",
        type: "expense",
        amount: 40000,
        wallet: "ShopeePay",
        date: "2026-11-23",
        time: "07:30",
        icon: "commute"
      },
      {
        id: "tx-107",
        title: "Uang Saku Bulanan Orang Tua",
        merchant: "Transfer Rutin - Mandiri Livin",
        category: "Uang Saku",
        type: "income",
        amount: 1000000,
        wallet: "Bank Mandiri",
        date: "2026-11-20",
        time: "09:00",
        icon: "account_balance"
      },
      {
        id: "tx-108",
        title: "Paket Data & WiFi Kos",
        merchant: "Iuran WiFi Kamar 12",
        category: "Kebutuhan Kos",
        type: "expense",
        amount: 75000,
        wallet: "GoPay e-Wallet",
        date: "2026-11-15",
        time: "10:05",
        icon: "wifi"
      },
      {
        id: "tx-109",
        title: "Makan Malam Warmindo",
        merchant: "Warmindo Mas Adit",
        category: "Makanan",
        type: "expense",
        amount: 18000,
        wallet: "Tunai Dompet Utama",
        date: "2026-11-12",
        time: "20:15",
        icon: "ramen_dining"
      }
    ],
    budgets: [
      {
        id: "b-1",
        category: "Makanan",
        title: "Makanan & Minuman",
        subtitle: "Warteg, kantin, galon",
        limit: 250000,
        baseSpent: 142000,
        icon: "restaurant",
        ruleGroup: "50% Pokok (Needs)",
        locked: false
      },
      {
        id: "b-2",
        category: "Transport",
        title: "Transportasi Kampus",
        subtitle: "KRL Commuter, ojol, bensin",
        limit: 100000,
        baseSpent: 11000,
        icon: "directions_subway",
        ruleGroup: "50% Pokok (Needs)",
        locked: false
      },
      {
        id: "b-3",
        category: "Pendidikan",
        title: "Buku, Kuliah & ATK",
        subtitle: "Fotokopi modul, pulpen, print",
        limit: 100000,
        baseSpent: 0,
        icon: "menu_book",
        ruleGroup: "50% Pokok (Needs)",
        locked: false
      },
      {
        id: "b-4",
        category: "Hiburan",
        title: "Nongkrong & Kopi",
        subtitle: "Kedai kopi, bioskop, jajan",
        limit: 50000,
        baseSpent: 25000,
        icon: "local_cafe",
        ruleGroup: "30% Keinginan (Wants)",
        locked: false
      },
      {
        id: "b-5",
        category: "Kebutuhan Kos",
        title: "Kebutuhan Kos & Pulsa",
        subtitle: "Laundry, paket data, sabun mandi",
        limit: 100000,
        baseSpent: 0,
        icon: "house",
        ruleGroup: "50% Pokok (Needs)",
        locked: false
      },
      {
        id: "b-6",
        category: "Tabungan",
        title: "Dana Darurat & Tabungan",
        subtitle: "Disisihkan di awal bulan (Bibit/Reksadana)",
        limit: 200000,
        baseSpent: 200000,
        icon: "savings",
        ruleGroup: "20% Tabungan (Savings)",
        isSavingsGoal: true,
        locked: true
      }
    ]
  };

  function clone(obj) {
    return JSON.parse(JSON.stringify(obj));
  }

  function loadState() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (raw) {
        const parsed = JSON.parse(raw);
        if (parsed && Array.isArray(parsed.transactions) && Array.isArray(parsed.budgets)) {
          return parsed;
        }
      }
    } catch (e) {
      console.warn("Gagal membaca localStorage:", e);
    }
    const fresh = clone(DEFAULT_STATE);
    saveState(fresh);
    return fresh;
  }

  function saveState(state) {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    } catch (e) {
      console.warn("Gagal menyimpan localStorage:", e);
    }
  }

  function resetDemoState() {
    const fresh = clone(DEFAULT_STATE);
    saveState(fresh);
    return fresh;
  }

  function formatRupiah(amount, withPrefix = true) {
    const formatted = new Intl.NumberFormat("id-ID").format(Math.abs(Number(amount) || 0));
    return withPrefix ? `Rp ${formatted}` : formatted;
  }

  function formatRupiahCompact(amount, withPrefix = true) {
    const formatted = new Intl.NumberFormat("id-ID").format(Math.abs(Number(amount) || 0));
    return withPrefix ? `Rp${formatted}` : formatted;
  }

  function formatDateID(dateStr) {
    if (!dateStr) return "-";
    const parts = dateStr.split("-");
    if (parts.length !== 3) return dateStr;
    const months = ["Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des"];
    const mIdx = parseInt(parts[1], 10) - 1;
    const day = parseInt(parts[2], 10);
    return `${day} ${months[mIdx] || parts[1]} ${parts[0]}`;
  }

  function getGroupLabel(dateStr) {
    const today = new Date().toISOString().split("T")[0];
    if (dateStr === today || dateStr === "2026-11-26") {
      return `Terbaru • ${formatDateID(dateStr)}`;
    }
    if (dateStr === "2026-11-25") {
      return `Kemarin • ${formatDateID(dateStr)}`;
    }
    return `Riwayat • ${formatDateID(dateStr)}`;
  }

  function computeSummary(state) {
    let totalIncome = 0;
    let totalExpense = 0;
    state.transactions.forEach((tx) => {
      if (tx.type === "income") totalIncome += Number(tx.amount) || 0;
      else totalExpense += Number(tx.amount) || 0;
    });

    const totalBalance = totalIncome - totalExpense;

    const expenseBudgets = state.budgets.filter((b) => !b.isSavingsGoal);
    const totalBudgetLimit = expenseBudgets.reduce((sum, b) => sum + Number(b.limit), 0);

    const budgetsWithStats = state.budgets.map((b) => {
      const txList = state.transactions.filter((tx) => {
        if (b.isSavingsGoal) return false;
        return tx.type === "expense" && tx.category.toLowerCase() === b.category.toLowerCase();
      });
      const txSpent = txList.reduce((sum, tx) => sum + Number(tx.amount), 0);
      const spent = b.isSavingsGoal ? Number(b.baseSpent || 0) : txSpent + Number(b.baseSpent || 0);
      const pct = b.limit > 0 ? Math.round((spent / b.limit) * 100) : 0;
      const remaining = b.limit - spent;
      return {
        ...b,
        spent,
        pct,
        remaining,
        txCount: txList.length
      };
    });

    const totalBudgetSpent = budgetsWithStats
      .filter((b) => !b.isSavingsGoal)
      .reduce((sum, b) => sum + b.spent, 0);

    const budgetUsagePct = totalBudgetLimit > 0 ? Math.round((totalBudgetSpent / totalBudgetLimit) * 100) : 0;

    return {
      totalIncome,
      totalExpense,
      totalBalance,
      totalBudgetLimit,
      totalBudgetSpent,
      budgetRemaining: Math.max(0, totalBudgetLimit - totalBudgetSpent),
      budgetUsagePct,
      budgetsWithStats
    };
  }

  function getCategoryIcon(category, type) {
    const map = {
      "Makanan": "restaurant",
      "Makanan & Minuman": "restaurant",
      "Transport": "two_wheeler",
      "Transportasi": "two_wheeler",
      "Pendidikan": "menu_book",
      "Kuliah": "menu_book",
      "Hiburan": "local_cafe",
      "Nongkrong": "local_cafe",
      "Kebutuhan Kos": "wifi",
      "Tagihan": "bolt",
      "Belanja": "shopping_bag",
      "Freelance": "payments",
      "Uang Saku": "account_balance",
      "Beasiswa": "school",
      "Hadiah": "redeem"
    };
    return map[category] || (type === "income" ? "account_balance_wallet" : "receipt_long");
  }

  function escapeHtml(str) {
    return String(str || "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function showToast(message, icon = "check_circle") {
    let toast = document.getElementById("duitku-toast");
    if (!toast) {
      toast = document.createElement("div");
      toast.id = "duitku-toast";
      toast.className =
        "fixed bottom-24 lg:bottom-8 left-1/2 -translate-x-1/2 z-[70] bg-inverse-surface text-inverse-on-surface px-4 py-2.5 rounded-full font-label-md text-label-md shadow-xl flex items-center gap-2 transition-all duration-300 opacity-0 pointer-events-none translate-y-2 max-w-[90vw]";
      toast.innerHTML =
        '<span class="material-symbols-outlined text-[18px] text-secondary-container" id="duitku-toast-icon">check_circle</span><span class="truncate" id="duitku-toast-text"></span>';
      document.body.appendChild(toast);
    }
    const textEl = document.getElementById("duitku-toast-text");
    const iconEl = document.getElementById("duitku-toast-icon");
    if (textEl) textEl.textContent = message;
    if (iconEl) iconEl.textContent = icon;

    toast.classList.remove("opacity-0", "pointer-events-none", "translate-y-2");
    toast.classList.add("opacity-100", "translate-y-0");

    clearTimeout(toast._timer);
    toast._timer = setTimeout(() => {
      toast.classList.add("opacity-0", "pointer-events-none", "translate-y-2");
      toast.classList.remove("opacity-100", "translate-y-0");
    }, 2600);
  }

  function renderAppShell(options) {
    const activePage = options.activePage || "dashboard";
    const pageTitle = options.pageTitle || "Beranda";
    const state = loadState();
    const shortName = escapeHtml(state.user.shortName || state.user.name.split(" ")[0] || "Nabila");
    const fullName = escapeHtml(state.user.name || "Nabila Putri Utami");
    const role = escapeHtml(state.user.role || "Mahasiswa");

    const desktopNavItems = [
      { id: "dashboard", label: "Beranda", href: "index.html", icon: "grid_view" },
      { id: "transaksi", label: "Transaksi", href: "transaksi.html", icon: "receipt_long" },
      { id: "statistik", label: "Statistik & Analisis", href: "statistik.html", icon: "monitoring" },
      { id: "anggaran", label: "Anggaran", href: "anggaran.html", icon: "pie_chart" },
      { id: "pengaturan", label: "Pengaturan", href: "pengaturan.html", icon: "settings" }
    ];

    const mobileNavItems = [
      { id: "dashboard", label: "Beranda", href: "index.html", icon: "home" },
      { id: "transaksi", label: "Transaksi", href: "transaksi.html", icon: "receipt_long" },
      { id: "tambah", label: "Tambah", href: "tambah-transaksi.html", icon: "add", center: true },
      { id: "statistik", label: "Statistik", href: "statistik.html", icon: "bar_chart" },
      {
        id: "profil",
        label: "Profil",
        href: activePage === "pengaturan" ? "pengaturan.html" : "anggaran.html",
        icon: "manage_accounts",
        match: ["anggaran", "pengaturan"]
      }
    ];

    const sidebarEl = document.getElementById("app-sidebar");
    if (sidebarEl) {
      sidebarEl.className =
        "hidden lg:flex fixed left-0 top-0 h-full w-64 bg-surface-container-lowest z-50 flex-col justify-between shadow-[0_1px_8px_rgba(0,0,0,0.04)]";
      sidebarEl.innerHTML = `
        <div class="flex flex-col">
          <div class="px-space-lg pt-space-lg pb-space-md">
            <a href="index.html" class="flex items-center gap-space-sm group">
              <div class="w-10 h-10 rounded-xl bg-primary-container flex items-center justify-center group-hover:scale-105 transition-transform">
                <span class="material-symbols-outlined text-secondary-container text-[22px]">account_balance_wallet</span>
              </div>
              <div>
                <span class="font-headline-md text-headline-md font-bold tracking-tight text-primary leading-none block">DuitKu</span>
                <span class="font-label-sm text-label-sm text-on-surface-variant font-medium block mt-space-xs">Uangmu, Kendalimu</span>
              </div>
            </a>
          </div>
          <div class="px-space-md py-space-sm">
            <a href="tambah-transaksi.html" class="w-full flex items-center justify-center gap-space-sm bg-primary-container text-on-primary font-label-md text-label-md py-3 px-space-md rounded-xl shadow-[0_8px_16px_rgba(22,61,50,0.15)] hover:bg-primary transition-all duration-200 active:scale-[0.98]">
              <span class="material-symbols-outlined text-[18px]">add_circle</span>
              <span>Tambah Transaksi</span>
            </a>
          </div>
          <nav class="px-space-md py-space-sm flex flex-col gap-1">
            ${desktopNavItems
              .map((item) => {
                const isActive = item.id === activePage;
                const cls = isActive
                  ? "bg-secondary-container text-primary font-semibold"
                  : "text-on-surface-variant hover:bg-surface-container-high hover:text-on-surface";
                return `
                <a href="${item.href}" ${isActive ? 'aria-current="page"' : ""} class="flex items-center gap-space-sm px-3.5 py-2.5 rounded-xl transition-all duration-150 ${cls}">
                  <span class="material-symbols-outlined text-[20px]">${item.icon}</span>
                  <span class="font-body-md text-body-md">${item.label}</span>
                </a>`;
              })
              .join("")}
          </nav>
        </div>
        <div class="p-space-md">
          <a href="pengaturan.html" class="bg-surface-container-low hover:bg-surface-container rounded-xl p-space-sm flex items-center gap-space-sm transition-colors">
            <div class="relative flex-shrink-0">
              <div class="w-9 h-9 rounded-full bg-primary-container flex items-center justify-center">
                <span class="material-symbols-outlined text-secondary-container text-[18px]">person</span>
              </div>
              <span class="absolute bottom-0 right-0 w-2.5 h-2.5 rounded-full bg-secondary ring-2 ring-surface-container-lowest"></span>
            </div>
            <div class="min-w-0 flex-1">
              <p class="font-label-md text-label-md text-primary font-bold truncate" data-user-short-name>${shortName}</p>
              <p class="font-body-sm text-body-sm text-on-surface-variant truncate">${role}</p>
              <div class="flex items-center gap-1 mt-0.5">
                <span class="w-1.5 h-1.5 rounded-full bg-secondary inline-block"></span>
                <span class="font-label-sm text-label-sm text-secondary font-medium">Online / Sinkron</span>
              </div>
            </div>
          </a>
        </div>
      `;
    }

    const headerEl = document.getElementById("app-header");
    if (headerEl) {
      const todayLabel = new Date().toLocaleDateString("id-ID", {
        weekday: "long",
        day: "numeric",
        month: "long",
        year: "numeric"
      });
      headerEl.className =
        "fixed top-0 left-0 lg:left-64 right-0 h-16 bg-surface/85 backdrop-blur-xl shadow-[0_1px_8px_rgba(0,0,0,0.04)] z-40 flex items-center justify-between px-margin lg:px-gutter-desktop pt-safe";
      headerEl.innerHTML = `
        <div class="flex items-center gap-space-sm lg:hidden">
          ${
            activePage === "tambah"
              ? `<button type="button" onclick="history.length > 1 ? history.back() : location.href='index.html'" class="w-9 h-9 rounded-full flex items-center justify-center text-primary hover:bg-surface-container transition-colors" aria-label="Kembali">
                  <span class="material-symbols-outlined text-[22px]">arrow_back</span>
                </button>`
              : `<a href="index.html" class="w-9 h-9 rounded-xl bg-primary-container flex items-center justify-center">
                  <span class="material-symbols-outlined text-secondary-container text-[20px]">account_balance_wallet</span>
                </a>`
          }
          <div class="flex items-center gap-1.5">
            <span class="font-headline-sm text-headline-sm text-primary font-bold tracking-tight">DuitKu</span>
            <span class="text-outline-variant">•</span>
            <span class="font-body-sm text-body-sm text-on-surface-variant truncate max-w-[140px]">${escapeHtml(pageTitle)}</span>
          </div>
        </div>
        <div class="hidden lg:flex items-center gap-space-md flex-1 max-w-md">
          <form class="relative w-full" id="global-search-form">
            <span class="material-symbols-outlined absolute left-3 top-1/2 -translate-y-1/2 text-on-surface-variant text-[20px]">search</span>
            <input id="global-search-input" class="w-full bg-surface-container-lowest text-on-surface font-body-md text-body-md placeholder:text-on-surface-variant pl-10 pr-space-md py-2 rounded-lg outline-none focus:ring-2 focus:ring-secondary-container/50 transition-all" placeholder="Cari transaksi, dompet, kategori..." type="text" />
          </form>
        </div>
        <div class="flex items-center gap-space-sm lg:gap-space-md">
          <div class="hidden xl:flex items-center gap-space-xs text-on-surface-variant">
            <span class="material-symbols-outlined text-[18px]">calendar_today</span>
            <span class="font-label-md text-label-md">${todayLabel}</span>
          </div>
          <a href="tambah-transaksi.html" class="hidden sm:flex items-center gap-space-xs bg-secondary-container text-primary font-label-md text-label-md py-2 px-space-md rounded-lg hover:bg-secondary-fixed transition-colors duration-150">
            <span class="material-symbols-outlined text-[18px]">post_add</span>
            <span>Tambah Catatan</span>
          </a>
          <div class="relative">
            <button id="notif-toggle-btn" aria-label="Notifikasi" class="w-10 h-10 rounded-lg bg-surface-container-lowest flex items-center justify-center text-on-surface-variant hover:text-on-surface hover:bg-surface-container transition-all relative" type="button">
              <span class="material-symbols-outlined text-[20px]">notifications</span>
              <span class="absolute top-2 right-2 w-2 h-2 rounded-full bg-error"></span>
            </button>
            <div id="notif-popover" class="hidden absolute right-0 mt-2 w-72 bg-surface-container-lowest rounded-xl shadow-xl p-space-md border border-outline-variant/20 z-50">
              <div class="flex items-center justify-between mb-2">
                <span class="font-label-md text-label-md text-primary font-bold">Notifikasi Pintar</span>
                <span class="font-label-sm text-label-sm px-2 py-0.5 rounded-full bg-error-container text-on-error-container font-semibold">1 Baru</span>
              </div>
              <div class="p-2.5 rounded-lg bg-surface-container-low text-body-sm text-on-surface-variant">
                <p class="font-semibold text-primary">Pos Nongkrong &amp; Kopi 90% Terpakai</p>
                <p class="mt-0.5">Sisa anggaran Rp 5.000. Pertimbangkan seduh kopi di kos minggu ini.</p>
              </div>
              <a href="anggaran.html" class="mt-2.5 block text-center font-label-sm text-label-sm text-secondary font-bold hover:underline">Cek Batas Anggaran →</a>
            </div>
          </div>
          <a href="pengaturan.html" title="${fullName}" class="w-9 h-9 rounded-full bg-primary flex items-center justify-center hover:opacity-90 transition-opacity">
            <span class="material-symbols-outlined text-on-primary text-[18px]">person</span>
          </a>
        </div>
      `;

      const globalForm = document.getElementById("global-search-form");
      const globalInput = document.getElementById("global-search-input");
      if (globalForm && globalInput) {
        globalForm.addEventListener("submit", (e) => {
          e.preventDefault();
          const q = globalInput.value.trim();
          if (activePage === "transaksi") {
            const pageSearch = document.getElementById("tx-search-input");
            if (pageSearch) {
              pageSearch.value = q;
              pageSearch.dispatchEvent(new Event("input"));
            }
          } else {
            location.href = q ? `transaksi.html?q=${encodeURIComponent(q)}` : "transaksi.html";
          }
        });
      }

      const notifBtn = document.getElementById("notif-toggle-btn");
      const notifPop = document.getElementById("notif-popover");
      if (notifBtn && notifPop) {
        notifBtn.addEventListener("click", (e) => {
          e.stopPropagation();
          notifPop.classList.toggle("hidden");
        });
        document.addEventListener("click", () => {
          notifPop.classList.add("hidden");
        });
      }
    }

    const mobileNavEl = document.getElementById("app-mobile-nav");
    if (mobileNavEl) {
      mobileNavEl.className =
        "lg:hidden fixed bottom-0 inset-x-0 z-50 pb-safe bg-surface-container-lowest/95 backdrop-blur-xl shadow-[0_-4px_20px_rgba(16,44,38,0.06)] border-t border-primary/5";
      mobileNavEl.innerHTML = `
        <div class="flex items-center justify-around h-16 px-space-xs relative">
          ${mobileNavItems
            .map((item) => {
              if (item.center) {
                return `
                <div class="relative flex items-center justify-center -top-4">
                  <a href="${item.href}" aria-label="Tambah Transaksi" class="flex items-center justify-center w-[52px] h-[52px] rounded-full bg-primary-container text-secondary-container shadow-[0_8px_16px_rgba(22,61,50,0.25)] hover:bg-tertiary transition-transform active:scale-95">
                    <span class="material-symbols-outlined text-[28px]">add</span>
                  </a>
                </div>`;
              }
              const isActive = item.match ? item.match.includes(activePage) : item.id === activePage;
              const cls = isActive
                ? "text-primary-container font-semibold"
                : "text-on-surface-variant hover:text-on-surface";
              return `
              <a href="${item.href}" ${isActive ? 'aria-current="page"' : ""} class="flex flex-col items-center justify-center min-w-[48px] min-h-[44px] transition-colors ${cls}">
                <span class="material-symbols-outlined text-[22px]" ${isActive ? 'style="font-variation-settings: \'FILL\' 1;"' : ""}>${item.icon}</span>
                <span class="font-label-sm text-label-sm mt-0.5">${item.label}</span>
              </a>`;
            })
            .join("")}
        </div>
      `;
    }
  }

  global.DuitKu = {
    STORAGE_KEY,
    DEFAULT_STATE,
    loadState,
    saveState,
    resetDemoState,
    formatRupiah,
    formatRupiahCompact,
    formatDateID,
    getGroupLabel,
    computeSummary,
    getCategoryIcon,
    escapeHtml,
    showToast,
    renderAppShell
  };
})(window);

import { initializeApp, getApps, deleteApp } from 'https://www.gstatic.com/firebasejs/11.6.1/firebase-app.js';
    import { getAuth, signInAnonymously, onAuthStateChanged } from 'https://www.gstatic.com/firebasejs/11.6.1/firebase-auth.js';
    import { getFirestore, doc, getDoc, setDoc, onSnapshot } from 'https://www.gstatic.com/firebasejs/11.6.1/firebase-firestore.js';

    const STORAGE_KEY = 'SRA_COMPANY_APP_STATE_V1';
    const FB_CONFIG_KEY = 'SRA_COMPANY_FIREBASE_CONFIG_V1';

    const APPLIANCE_SHOWCASE = [
      {
        title: 'Air Conditioners (Split & Window)',
        desc: 'Installation, jet pump servicing, PCB repair, gas charging & seasonal maintenance for all brands.',
        brands: 'LG • Godrej • Lloyd • Voltas • Daikin',
        img: 'https://images.unsplash.com/photo-1631545806609-410044b04e05?auto=format&fit=crop&w=800&q=80'
      },
      {
        title: 'Refrigerators & Deep Freezers',
        desc: 'Compressor diagnostics, cooling fault resolution, thermostat/sensor replacement & door seal care.',
        brands: 'LG • Godrej • Samsung • Whirlpool • Haier',
        img: 'https://images.unsplash.com/photo-1584568694244-14fbdf83bd30?auto=format&fit=crop&w=800&q=80'
      },
      {
        title: 'Washing Machines (Front & Top Load)',
        desc: 'Drum/spin repair, water inlet & drain pump service, motor & control board troubleshooting.',
        brands: 'LG • Godrej • IFB • Samsung • Whirlpool',
        img: 'https://images.unsplash.com/photo-1626806787461-102c1bfaaea1?auto=format&fit=crop&w=800&q=80'
      },
      {
        title: 'LED / Smart Televisions',
        desc: 'Backlight & panel inspection, power supply/motherboard service, wall mounting & setup support.',
        brands: 'LG • Lloyd • Samsung • Sony • Local LED',
        img: 'https://images.unsplash.com/photo-1593359677879-a4bb92f829d1?auto=format&fit=crop&w=800&q=80'
      },
      {
        title: 'Microwave Ovens & Kitchen Appliances',
        desc: 'Magnetron & heating checks, turntable/touchpad repair, and safe kitchen appliance servicing.',
        brands: 'IFB • LG • Samsung • Godrej • Local',
        img: 'https://images.unsplash.com/photo-1585659722983-3a677dabf23d?auto=format&fit=crop&w=800&q=80'
      },
      {
        title: 'Water Purifiers & Home Electronics',
        desc: 'RO filter servicing, pump/SMPS check, coolers, geysers & local brand electronics support.',
        brands: 'All Major & Local Electronics Brands',
        img: 'https://images.unsplash.com/photo-1556911220-bff31c812dba?auto=format&fit=crop&w=800&q=80'
      }
    ];

    function getCurrentMonthStr() {
      const now = new Date();
      return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`;
    }

    function createInitialState() {
      const month = getCurrentMonthStr();
      return {
        settings: {
          companyName: 'SRA COMPANY',
          workDetails: 'Deals in Electronics All Brand After Sales Service',
          office: 'GODDA',
          contact: '8709078027',
          proprietor: 'SOHAIB IQBAL',
          maskedCallerId: '8539013399',
          gstin: '20ABCDS1234F1Z5'
        },
        users: [
          { id: 'SOHAIBSRA', name: 'Sohaib Iqbal (Owner)', role: 'admin', phone: '8709078027', password: 'admin123', active: true },
          { id: 'BACK01', name: 'Priya Verma', role: 'backend', phone: '9835000001', password: 'back123', active: true },
          { id: 'TECH01', name: 'Ramesh Yadav', role: 'technician', phone: '9835000002', password: 'tech123', active: true },
          { id: 'TECH02', name: 'Deepak Mandal', role: 'technician', phone: '9835000003', password: 'tech123', active: true }
        ],
        calls: [
          {
            id: 'SRA-1001',
            month,
            customerName: 'Anil Bhagat',
            customerPhone: '9431122334',
            address: 'Near Gandhi Maidan, Godda',
            brand: 'LG',
            product: 'Split AC 1.5 Ton',
            model: 'LS-Q18YNZA',
            serial: '304LGAC9821',
            companyOd: 'OD-LG-88412',
            warrantyType: 'Warranty',
            issue: 'Indoor unit blinking error & low cooling',
            assignedTechId: 'TECH01',
            status: 'Assigned',
            techRemarks: 'Scheduled visit today.',
            backendRemarks: '',
            paymentAmount: 0,
            paymentMode: 'Not Applicable (Warranty)',
            selfAttended: false,
            createdAt: new Date().toISOString()
          },
          {
            id: 'SRA-1002',
            month,
            customerName: 'Sunita Devi',
            customerPhone: '9934455667',
            address: 'Poraiyahat Road, Godda',
            brand: 'Godrej',
            product: 'Double Door Refrigerator',
            model: 'RF EON 265C',
            serial: 'GDJ992104',
            companyOd: 'OD-GDJ-55109',
            warrantyType: 'OW',
            issue: 'Fridge section not cooling properly',
            assignedTechId: 'TECH01',
            status: 'Work Done',
            techRemarks: 'Replaced defrost sensor and cleared drain line. Cooling normal.',
            backendRemarks: '',
            paymentAmount: 850,
            paymentMode: 'Cash Collected',
            selfAttended: false,
            createdAt: new Date().toISOString()
          },
          {
            id: 'SRA-1003',
            month,
            customerName: 'Vikash Jha',
            customerPhone: '9123456780',
            address: 'Mahagama Main Road, Godda',
            brand: 'Local Brand',
            product: '32 inch LED TV',
            model: 'LX-32HD',
            serial: 'LOC320091',
            companyOd: '',
            warrantyType: 'Local',
            issue: 'No display backlight',
            assignedTechId: 'TECH02',
            status: 'Closed',
            techRemarks: 'Replaced LED backlight strip.',
            backendRemarks: 'Spoke with customer; TV working fine. Call closed.',
            paymentAmount: 1200,
            paymentMode: 'UPI / Online Collected',
            selfAttended: false,
            createdAt: new Date().toISOString()
          }
        ],
        inventory: [
          { id: 'PRT-1', name: 'AC PCB Board (Universal / Inverter)', source: 'Company', stockQty: 8, warrantyConsumed: 2, owConsumed: 3, unitCost: 1400, paymentStatus: 'Paid' },
          { id: 'PRT-2', name: 'R32 / R410A Refrigerant Gas Can', source: 'Local Purchase', stockQty: 12, warrantyConsumed: 1, owConsumed: 5, unitCost: 950, paymentStatus: 'Paid' },
          { id: 'PRT-3', name: 'LED Backlight Strip Set', source: 'Local Purchase', stockQty: 6, warrantyConsumed: 0, owConsumed: 4, unitCost: 550, paymentStatus: 'Due' },
          { id: 'PRT-4', name: 'Washing Machine Drain Pump', source: 'Company', stockQty: 5, warrantyConsumed: 2, owConsumed: 1, unitCost: 420, paymentStatus: 'Paid' }
        ],
        rentals: [
          { id: 'RNT-1', techId: 'TECH01', partId: 'PRT-2', partName: 'R32 / R410A Refrigerant Gas Can', qty: 2, issuedDate: new Date().toISOString().slice(0, 10), status: 'On Rental' }
        ]
      };
    }

    let appState = loadLocalState();
    let currentUser = null;
    let selectedLoginRole = 'technician';
    let lastCreatedTicketId = '';
    let deferredInstallPrompt = null;
    let firestoreUnsubscribe = null;
    let isRemoteUpdating = false;

    function loadLocalState() {
      try {
        const raw = localStorage.getItem(STORAGE_KEY);
        if (!raw) {
          const init = createInitialState();
          localStorage.setItem(STORAGE_KEY, JSON.stringify(init));
          return init;
        }
        return JSON.parse(raw);
      } catch {
        return createInitialState();
      }
    }

    function persistState(syncRemote = true) {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(appState));
      if (syncRemote && !isRemoteUpdating && window.__sraFirestoreSave) {
        window.__sraFirestoreSave(appState);
      }
    }

    // Toast Helper
    window.showToast = function (message, type = 'info') {
      const container = document.getElementById('toastContainer');
      const colors = {
        info: 'bg-slate-900 text-white border-slate-700',
        success: 'bg-emerald-700 text-white border-emerald-600',
        error: 'bg-rose-700 text-white border-rose-600',
        warn: 'bg-amber-600 text-white border-amber-500'
      };
      const el = document.createElement('div');
      el.className = `px-4 py-3 rounded-xl border shadow-lg text-xs sm:text-sm font-semibold pointer-events-auto transition ${colors[type] || colors.info}`;
      el.textContent = message;
      container.appendChild(el);
      setTimeout(() => {
        el.style.opacity = '0';
        setTimeout(() => el.remove(), 250);
      }, 3200);
    };

    window.closeModal = function (id) {
      document.getElementById(id).classList.add('hidden');
    };

    // Portal Routing: Strictly separate Customer vs Team/Admin
    function getRequestedPortal() {
      const params = new URLSearchParams(window.location.search);
      const qPortal = (params.get('portal') || '').toLowerCase();
      const hash = (window.location.hash || '').toLowerCase();
      if (qPortal === 'staff' || qPortal === 'team' || qPortal === 'admin' || hash === '#staff' || hash === '#team') {
        return 'staff';
      }
      return 'customer';
    }

    window.switchPortal = function (portal) {
      const isStaff = portal === 'staff';
      document.getElementById('customerPortal').classList.toggle('hidden', isStaff);
      document.getElementById('staffPortal').classList.toggle('hidden', !isStaff);

      const custBtn = document.getElementById('navCustomerBtn');
      const staffBtn = document.getElementById('navStaffBtn');

      if (!isStaff) {
        custBtn.className = 'px-3 py-1 rounded-md text-xs font-semibold bg-blue-600 text-white transition cursor-pointer';
        staffBtn.className = 'px-3 py-1 rounded-md text-xs font-semibold text-slate-300 hover:text-white transition cursor-pointer';
        const url = new URL(window.location.href);
        url.searchParams.set('portal', 'customer');
        url.hash = '#customer';
        history.replaceState(null, '', url.toString());
        renderCustomerPortal();
      } else {
        staffBtn.className = 'px-3 py-1 rounded-md text-xs font-semibold bg-blue-600 text-white transition cursor-pointer';
        custBtn.className = 'px-3 py-1 rounded-md text-xs font-semibold text-slate-300 hover:text-white transition cursor-pointer';
        const url = new URL(window.location.href);
        url.searchParams.set('portal', 'staff');
        url.hash = '#staff';
        history.replaceState(null, '', url.toString());
        renderStaffPortal();
      }
    };

    // PWA Install Support
    window.addEventListener('beforeinstallprompt', (e) => {
      e.preventDefault();
      deferredInstallPrompt = e;
      document.getElementById('installAppBtn').classList.remove('hidden');
      document.getElementById('installAppBtn').classList.add('inline-flex');
    });

    window.triggerAppInstall = async function () {
      if (!deferredInstallPrompt) return;
      deferredInstallPrompt.prompt();
      await deferredInstallPrompt.userChoice;
      deferredInstallPrompt = null;
      document.getElementById('installAppBtn').classList.add('hidden');
    };

    // Shareable Links Modal
    window.openShareLinksModal = function () {
      const base = `${window.location.origin}${window.location.pathname}`;
      document.getElementById('customerPortalLinkField').value = `${base}?portal=customer#customer`;
      document.getElementById('staffPortalLinkField').value = `${base}?portal=staff#staff`;
      document.getElementById('shareLinksModal').classList.remove('hidden');
    };

    window.copyLinkField = function (inputId) {
      const el = document.getElementById(inputId);
      navigator.clipboard?.writeText(el.value);
      showToast('Link copied to clipboard!', 'success');
    };

    // =====================================================================
    // CUSTOMER PORTAL RENDER & ACTIONS
    // =====================================================================
    function renderCustomerPortal() {
      const s = appState.settings;
      document.getElementById('headerCompanyName').textContent = s.companyName;
      document.getElementById('headerTagline').textContent = s.workDetails;
      document.getElementById('heroCompanyTitle').textContent = s.companyName;
      document.getElementById('heroWorkDetails').textContent = s.workDetails;
      document.getElementById('infoCentreName').textContent = s.companyName;
      document.getElementById('infoProprietor').textContent = s.proprietor;
      document.getElementById('infoOffice').textContent = s.office;
      document.getElementById('infoContactLink').textContent = s.contact;
      document.getElementById('infoContactLink').href = `tel:${s.contact}`;

      const grid = document.getElementById('applianceShowcaseGrid');
      grid.innerHTML = APPLIANCE_SHOWCASE.map((item) => `
        <article class="bg-white rounded-2xl border border-slate-200 overflow-hidden shadow-sm hover:shadow-md transition flex flex-col">
          <div class="h-44 w-full bg-slate-200 overflow-hidden">
            <img src="${item.img}" alt="${item.title}" class="w-full h-full object-cover" loading="lazy" />
          </div>
          <div class="p-5 flex-1 flex flex-col justify-between space-y-3">
            <div>
              <h3 class="font-bold text-slate-900 text-base">${item.title}</h3>
              <p class="text-xs sm:text-sm text-slate-600 mt-1 leading-relaxed">${item.desc}</p>
            </div>
            <p class="text-[11px] font-semibold text-blue-700 bg-blue-50 px-2.5 py-1 rounded-lg inline-block">
              ${item.brands}
            </p>
          </div>
        </article>
      `).join('');
    }

    window.toggleCustCompanyOd = function () {
      const brand = document.getElementById('custBrand').value;
      const show = ['LG', 'Godrej', 'Lloyd'].includes(brand);
      document.getElementById('custOdFieldWrap').classList.toggle('hidden', !show);
    };

    window.handleCustomerComplaintSubmit = function (e) {
      e.preventDefault();
      const ticketId = `SRA-${1000 + appState.calls.length + 1}`;
      const newCall = {
        id: ticketId,
        month: getCurrentMonthStr(),
        customerName: document.getElementById('custName').value.trim(),
        customerPhone: document.getElementById('custPhone').value.trim(),
        address: document.getElementById('custAddress').value.trim(),
        brand: document.getElementById('custBrand').value,
        product: document.getElementById('custProduct').value,
        model: 'To Be Inspected',
        serial: 'To Be Inspected',
        companyOd: document.getElementById('custCompanyOd').value.trim(),
        warrantyType: document.getElementById('custWarrantyType').value,
        issue: document.getElementById('custIssue').value.trim(),
        assignedTechId: '',
        status: 'Open',
        techRemarks: '',
        backendRemarks: '',
        paymentAmount: 0,
        paymentMode: 'Pending Assessment',
        selfAttended: false,
        createdAt: new Date().toISOString()
      };

      appState.calls.unshift(newCall);
      persistState();
      lastCreatedTicketId = ticketId;

      document.getElementById('customerComplaintForm').reset();
      document.getElementById('custOdFieldWrap').classList.add('hidden');
      document.getElementById('createdTicketDisplay').textContent = `Ticket ID: ${ticketId}`;
      document.getElementById('bookingSuccessBox').classList.remove('hidden');
      showToast(`Complaint ${ticketId} registered!`, 'success');
    };

    window.copyCreatedTicket = function () {
      if (!lastCreatedTicketId) return;
      navigator.clipboard?.writeText(lastCreatedTicketId);
      showToast(`Copied ${lastCreatedTicketId}`, 'success');
    };

    window.handleTrackComplaint = function (e) {
      e.preventDefault();
      const query = document.getElementById('trackInput').value.trim().toLowerCase();
      const matches = appState.calls.filter(
        (c) => c.id.toLowerCase() === query || c.customerPhone.toLowerCase().includes(query)
      );

      const box = document.getElementById('trackResultContainer');
      if (!matches.length) {
        box.innerHTML = `
          <div class="p-4 rounded-xl bg-rose-50 border border-rose-200 text-xs sm:text-sm text-rose-800 font-medium">
            No complaint found matching "<strong>${query}</strong>". Please check your Ticket ID or 10-digit mobile number.
          </div>
        `;
        return;
      }

      box.innerHTML = matches.map((c) => {
        const tech = appState.users.find((u) => u.id === c.assignedTechId);
        const badgeStyle =
          c.status === 'Closed'
            ? 'bg-emerald-100 text-emerald-800'
            : c.status === 'Work Done'
            ? 'bg-blue-100 text-blue-800'
            : c.status === 'Pending'
            ? 'bg-amber-100 text-amber-800'
            : 'bg-slate-200 text-slate-800';

        return `
          <div class="p-4 rounded-xl border border-slate-200 bg-slate-50 space-y-2 text-xs sm:text-sm">
            <div class="flex items-center justify-between gap-2">
              <span class="font-extrabold text-slate-900 font-mono">${c.id}</span>
              <span class="px-2.5 py-0.5 rounded-full text-xs font-bold ${badgeStyle}">${c.status}</span>
            </div>
            <p class="font-semibold text-slate-800">${c.customerName} • ${c.brand} — ${c.product}</p>
            <p class="text-slate-600">Issue: ${c.issue}</p>
            <p class="text-slate-600">Technician: <strong>${tech ? tech.name : 'Assigning Soon'}</strong></p>
            ${c.techRemarks ? `<p class="text-slate-700 bg-white p-2 rounded-lg border border-slate-200"><strong>Service Update:</strong> ${c.techRemarks}</p>` : ''}
            ${c.backendRemarks ? `<p class="text-slate-700 bg-white p-2 rounded-lg border border-slate-200"><strong>Desk Note:</strong> ${c.backendRemarks}</p>` : ''}
          </div>
        `;
      }).join('');
    };

    // =====================================================================
    // STAFF PORTAL LOGIN & WORKSPACE ROUTING
    // =====================================================================
    window.selectLoginRole = function (role) {
      selectedLoginRole = role;
      const roles = ['technician', 'backend', 'admin'];
      roles.forEach((r) => {
        const btn = document.getElementById(`roleBtn${r.charAt(0).toUpperCase() + r.slice(1)}`);
        if (r === role) {
          btn.className = 'py-2.5 px-2 rounded-lg text-xs sm:text-sm font-bold bg-blue-600 text-white shadow-xs transition cursor-pointer';
        } else {
          btn.className = 'py-2.5 px-2 rounded-lg text-xs sm:text-sm font-bold text-slate-600 hover:text-slate-900 transition cursor-pointer';
        }
      });

      const idInput = document.getElementById('loginIdInput');
      if (role === 'admin') {
        idInput.placeholder = 'SOHAIBSRA';
      } else if (role === 'backend') {
        idInput.placeholder = 'BACK01';
      } else {
        idInput.placeholder = 'TECH01';
      }
    };

    window.handleStaffLogin = function (e) {
      e.preventDefault();
      const idVal = document.getElementById('loginIdInput').value.trim().toUpperCase();
      const passVal = document.getElementById('loginPassInput').value;

      const user = appState.users.find(
        (u) => u.id.toUpperCase() === idVal && u.password === passVal && u.active !== false
      );

      if (!user) {
        showToast('Invalid ID or Password, or account inactive.', 'error');
        return;
      }

      currentUser = user;
      document.getElementById('staffLoginForm').reset();
      showToast(`Welcome, ${user.name}!`, 'success');
      renderStaffPortal();
    };

    window.logoutStaff = function () {
      currentUser = null;
      renderStaffPortal();
      showToast('Logged out safely.', 'info');
    };

    function renderStaffPortal() {
      const sessionBar = document.getElementById('staffSessionBar');
      const loginCard = document.getElementById('staffLoginCard');
      const workspace = document.getElementById('staffWorkspace');

      if (!currentUser) {
        sessionBar.classList.add('hidden');
        workspace.classList.add('hidden');
        loginCard.classList.remove('hidden');
        selectLoginRole(selectedLoginRole);
        return;
      }

      loginCard.classList.add('hidden');
      sessionBar.classList.remove('hidden');
      workspace.classList.remove('hidden');

      const roleLabels = {
        technician: 'Field Technician',
        backend: 'Back End Team',
        admin: 'Admin (Owner)'
      };

      document.getElementById('sessionAvatar').textContent = currentUser.id.slice(0, 2).toUpperCase();
      document.getElementById('sessionUserName').textContent = currentUser.name;
      document.getElementById('sessionRoleBadge').textContent = `${roleLabels[currentUser.role]} (${currentUser.id})`;
      document.getElementById('sessionUserMeta').textContent = `${appState.settings.companyName} • ${appState.settings.office}`;

      buildWorkspaceTabs();
    }

    function buildWorkspaceTabs() {
      const tabsEl = document.getElementById('workspaceTabs');
      const techPanel = document.getElementById('technicianPanel');
      const backendPanel = document.getElementById('backendPanel');
      const adminPanel = document.getElementById('adminPanel');

      techPanel.classList.add('hidden');
      backendPanel.classList.add('hidden');
      adminPanel.classList.add('hidden');

      if (currentUser.role === 'technician') {
        tabsEl.innerHTML = `
          <button onclick="activateTab('tech_main')" class="px-4 py-2 rounded-xl bg-blue-600 text-white text-xs sm:text-sm font-bold cursor-pointer">
            My Calls &amp; Monthly Report
          </button>
          <button onclick="openSelfCallModal()" class="px-4 py-2 rounded-xl bg-emerald-50 text-emerald-700 hover:bg-emerald-100 border border-emerald-200 text-xs sm:text-sm font-bold cursor-pointer">
            + New Field Call Entry (Self Attend)
          </button>
        `;
        techPanel.classList.remove('hidden');
        if (!document.getElementById('techMonthFilter').value) {
          document.getElementById('techMonthFilter').value = getCurrentMonthStr();
        }
        renderTechnicianPanel();
      } else if (currentUser.role === 'backend') {
        tabsEl.innerHTML = `
          <button id="tabBeCalls" onclick="switchBackendSubtab('calls')" class="px-4 py-2 rounded-xl bg-blue-600 text-white text-xs sm:text-sm font-bold cursor-pointer">
            Leads &amp; All Calls
          </button>
          <button id="tabBeInventory" onclick="switchBackendSubtab('inventory')" class="px-4 py-2 rounded-xl text-slate-600 hover:bg-slate-100 text-xs sm:text-sm font-bold cursor-pointer">
            Inventory &amp; Rental Parts
          </button>
          <button id="tabBeBilling" onclick="switchBackendSubtab('billing')" class="px-4 py-2 rounded-xl text-slate-600 hover:bg-slate-100 text-xs sm:text-sm font-bold cursor-pointer">
            GST Bill &amp; Quotation
          </button>
        `;
        backendPanel.classList.remove('hidden');
        switchBackendSubtab('calls');
      } else if (currentUser.role === 'admin') {
        tabsEl.innerHTML = `
          <button id="tabAdmAnalytics" onclick="switchAdminSubtab('analytics')" class="px-4 py-2 rounded-xl bg-blue-600 text-white text-xs sm:text-sm font-bold cursor-pointer">
            Profit / Loss &amp; Brand Analytics
          </button>
          <button id="tabAdmEmployees" onclick="switchAdminSubtab('employees')" class="px-4 py-2 rounded-xl text-slate-600 hover:bg-slate-100 text-xs sm:text-sm font-bold cursor-pointer">
            Create &amp; Manage Employee IDs
          </button>
          <button id="tabAdmBeCalls" onclick="switchAdminSubtab('backend_calls')" class="px-4 py-2 rounded-xl text-slate-600 hover:bg-slate-100 text-xs sm:text-sm font-bold cursor-pointer">
            All Service Calls
          </button>
          <button id="tabAdmInventory" onclick="switchAdminSubtab('inventory')" class="px-4 py-2 rounded-xl text-slate-600 hover:bg-slate-100 text-xs sm:text-sm font-bold cursor-pointer">
            Inventory &amp; Rental
          </button>
          <button id="tabAdmBilling" onclick="switchAdminSubtab('billing')" class="px-4 py-2 rounded-xl text-slate-600 hover:bg-slate-100 text-xs sm:text-sm font-bold cursor-pointer">
            GST Bill &amp; Quotation
          </button>
          <button id="tabAdmSettings" onclick="switchAdminSubtab('settings')" class="px-4 py-2 rounded-xl text-slate-600 hover:bg-slate-100 text-xs sm:text-sm font-bold cursor-pointer">
            Centre Settings
          </button>
        `;
        adminPanel.classList.remove('hidden');
        switchAdminSubtab('analytics');
      }
    }

    // =====================================================================
    // PHASE 1: FIELD TECHNICIAN FUNCTIONS
    // =====================================================================
    window.renderTechnicianPanel = function () {
      if (!currentUser || currentUser.role !== 'technician') return;
      const selectedMonth = document.getElementById('techMonthFilter').value || getCurrentMonthStr();
      const statusFilter = document.getElementById('techStatusFilter').value;

      const monthCalls = appState.calls.filter(
        (c) => c.assignedTechId === currentUser.id && (c.month || getCurrentMonthStr()) === selectedMonth
      );

      const totalAssigned = monthCalls.length;
      const completed = monthCalls.filter((c) => ['Work Done', 'Closed'].includes(c.status)).length;
      const cancelled = monthCalls.filter((c) => c.status === 'Cancelled').length;
      const warrantyCount = monthCalls.filter((c) => c.warrantyType === 'Warranty').length;
      const owCount = monthCalls.filter((c) => c.warrantyType === 'OW').length;
      const localCount = monthCalls.filter((c) => c.warrantyType === 'Local').length;

      const stats = [
        { label: 'Total Assigned (Month)', val: totalAssigned, cls: 'bg-blue-50 border-blue-200 text-blue-900' },
        { label: 'Completed', val: completed, cls: 'bg-emerald-50 border-emerald-200 text-emerald-900' },
        { label: 'Cancelled', val: cancelled, cls: 'bg-rose-50 border-rose-200 text-rose-900' },
        { label: 'Warranty', val: warrantyCount, cls: 'bg-indigo-50 border-indigo-200 text-indigo-900' },
        { label: 'OW (Out of Warranty)', val: owCount, cls: 'bg-amber-50 border-amber-200 text-amber-900' },
        { label: 'Local Brand', val: localCount, cls: 'bg-slate-100 border-slate-300 text-slate-900' }
      ];

      document.getElementById('techStatsGrid').innerHTML = stats.map((s) => `
        <div class="p-4 rounded-2xl border ${s.cls}">
          <p class="text-[11px] font-bold uppercase tracking-wide opacity-80">${s.label}</p>
          <p class="text-2xl font-extrabold mt-1">${s.val}</p>
        </div>
      `).join('');

      let visibleCalls = appState.calls.filter((c) => c.assignedTechId === currentUser.id);
      if (statusFilter !== 'ALL') {
        visibleCalls = visibleCalls.filter((c) => c.status === statusFilter);
      }

      const listEl = document.getElementById('techCallsList');
      if (!visibleCalls.length) {
        listEl.innerHTML = `<p class="text-sm text-slate-500 col-span-2 py-4">No calls found for the selected filter.</p>`;
        return;
      }

      listEl.innerHTML = visibleCalls.map((c) => {
        const odBadge = c.companyOd
          ? `<span class="px-2 py-0.5 rounded bg-indigo-100 text-indigo-800 text-[11px] font-bold font-mono">OD: ${c.companyOd}</span>`
          : '';
        const selfBadge = c.selfAttended
          ? `<span class="px-2 py-0.5 rounded bg-emerald-100 text-emerald-800 text-[11px] font-bold">Self Attended</span>`
          : '';

        return `
          <div class="p-4 rounded-2xl border border-slate-200 bg-slate-50/70 space-y-3">
            <div class="flex items-start justify-between gap-2">
              <div>
                <div class="flex flex-wrap items-center gap-1.5">
                  <span class="font-mono font-extrabold text-sm text-slate-900">${c.id}</span>
                  <span class="px-2 py-0.5 rounded-full text-[11px] font-bold bg-blue-100 text-blue-800">${c.status}</span>
                  <span class="px-2 py-0.5 rounded-full text-[11px] font-bold bg-amber-100 text-amber-800">${c.warrantyType}</span>
                  ${odBadge}
                  ${selfBadge}
                </div>
                <h4 class="font-bold text-slate-900 text-base mt-1">${c.customerName}</h4>
                <p class="text-xs text-slate-600">${c.address}</p>
              </div>
            </div>

            <div class="text-xs text-slate-700 bg-white p-3 rounded-xl border border-slate-200 space-y-1">
              <p><strong>Brand &amp; Product:</strong> ${c.brand} — ${c.product}</p>
              <p><strong>Model / Serial:</strong> <span class="font-mono">${c.model || '-'}</span> / <span class="font-mono">${c.serial || '-'}</span></p>
              <p><strong>Issue:</strong> ${c.issue}</p>
              ${c.paymentAmount > 0 ? `<p><strong>OW Collection:</strong> ₹${Number(c.paymentAmount).toFixed(2)} (${c.paymentMode})</p>` : ''}
              ${c.techRemarks ? `<p><strong>Remarks:</strong> ${c.techRemarks}</p>` : ''}
            </div>

            <div class="flex flex-wrap items-center justify-between gap-2 pt-1">
              <button onclick="openMaskedCall('${c.customerName.replace(/'/g, "\'")}', '${c.customerPhone}')" class="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-700 text-white text-xs font-bold cursor-pointer">
                &#9742; Call Customer (ID: ${appState.settings.maskedCallerId})
              </button>
              <button onclick="openTechCallModal('${c.id}')" class="px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold cursor-pointer">
                Enter / Update Details
              </button>
            </div>
          </div>
        `;
      }).join('');
    };

    window.openMaskedCall = function (name, phone) {
      const masked = appState.settings.maskedCallerId || '8539013399';
      document.getElementById('mcCustomerName').textContent = name;
      document.getElementById('mcCustomerPhone').textContent = `Customer No: ${phone}`;
      document.getElementById('mcMaskedNumber').textContent = masked;
      document.getElementById('mcTelTrigger').href = `tel:${masked}`;
      document.getElementById('maskedCallModal').classList.remove('hidden');
    };

    function isOdRequired(brand, warrantyType) {
      const b = (brand || '').trim().toLowerCase();
      return ['lg', 'godrej', 'lloyd'].includes(b) || warrantyType === 'Warranty';
    }

    window.toggleTechOdField = function () {
      const brand = document.getElementById('tcCompany').value;
      const wType = document.getElementById('tcWarranty').value;
      document.getElementById('tcOdBox').classList.toggle('hidden', !isOdRequired(brand, wType));
    };

    window.openTechCallModal = function (callId) {
      const call = appState.calls.find((c) => c.id === callId);
      if (!call) return;

      document.getElementById('tcCallId').value = call.id;
      document.getElementById('techModalTitle').textContent = `Update Call ${call.id}`;
      document.getElementById('techModalSubtitle').textContent = `${call.customerName} • ${call.customerPhone} • ${call.address}`;
      document.getElementById('tcCompany').value = call.brand || '';
      document.getElementById('tcProduct').value = call.product || '';
      document.getElementById('tcModel').value = call.model && call.model !== 'To Be Inspected' ? call.model : '';
      document.getElementById('tcSerial').value = call.serial && call.serial !== 'To Be Inspected' ? call.serial : '';
      document.getElementById('tcWarranty').value = call.warrantyType || 'OW';
      document.getElementById('tcStatus').value = call.status === 'Closed' ? 'Work Done' : (call.status || 'Work Done');
      document.getElementById('tcCompanyOd').value = call.companyOd || '';
      document.getElementById('tcPaymentAmt').value = call.paymentAmount || 0;
      document.getElementById('tcPaymentMode').value = call.paymentMode || 'Cash Collected';
      document.getElementById('tcRemarks').value = call.techRemarks || '';

      toggleTechOdField();
      document.getElementById('techCallModal').classList.remove('hidden');
    };

    window.handleTechCallSubmit = function (e) {
      e.preventDefault();
      const id = document.getElementById('tcCallId').value;
      const idx = appState.calls.findIndex((c) => c.id === id);
      if (idx === -1) return;

      appState.calls[idx] = {
        ...appState.calls[idx],
        brand: document.getElementById('tcCompany').value.trim(),
        product: document.getElementById('tcProduct').value.trim(),
        model: document.getElementById('tcModel').value.trim(),
        serial: document.getElementById('tcSerial').value.trim(),
        warrantyType: document.getElementById('tcWarranty').value,
        companyOd: document.getElementById('tcCompanyOd').value.trim(),
        status: document.getElementById('tcStatus').value,
        paymentAmount: parseFloat(document.getElementById('tcPaymentAmt').value) || 0,
        paymentMode: document.getElementById('tcPaymentMode').value,
        techRemarks: document.getElementById('tcRemarks').value.trim()
      };

      persistState();
      closeModal('techCallModal');
      renderTechnicianPanel();
      showToast(`Call ${id} updated and sent to Back End.`, 'success');
    };

    // Self-Attended Field Call Entry
    window.openSelfCallModal = function () {
      document.getElementById('selfCallForm').reset();
      document.getElementById('scOdBox').classList.add('hidden');
      document.getElementById('selfCallModal').classList.remove('hidden');
    };

    window.toggleSelfOdField = function () {
      const brand = document.getElementById('scCompany').value;
      const wType = document.getElementById('scWarranty').value;
      document.getElementById('scOdBox').classList.toggle('hidden', !isOdRequired(brand, wType));
    };

    window.handleSelfCallSubmit = function (e) {
      e.preventDefault();
      if (!currentUser) return;
      const ticketId = `SRA-${1000 + appState.calls.length + 1}`;
      const newCall = {
        id: ticketId,
        month: getCurrentMonthStr(),
        customerName: document.getElementById('scCustName').value.trim(),
        customerPhone: document.getElementById('scCustPhone').value.trim(),
        address: document.getElementById('scAddress').value.trim(),
        brand: document.getElementById('scCompany').value.trim(),
        product: document.getElementById('scProduct').value.trim(),
        model: document.getElementById('scModel').value.trim(),
        serial: document.getElementById('scSerial').value.trim(),
        companyOd: document.getElementById('scCompanyOd').value.trim(),
        warrantyType: document.getElementById('scWarranty').value,
        issue: document.getElementById('scRemarks').value.trim(),
        assignedTechId: currentUser.id,
        status: document.getElementById('scStatus').value,
        techRemarks: document.getElementById('scRemarks').value.trim(),
        backendRemarks: '',
        paymentAmount: parseFloat(document.getElementById('scPaymentAmt').value) || 0,
        paymentMode: document.getElementById('scPaymentMode').value,
        selfAttended: true,
        createdAt: new Date().toISOString()
      };

      appState.calls.unshift(newCall);
      persistState();
      closeModal('selfCallModal');
      renderTechnicianPanel();
      showToast(`Self-attended field call ${ticketId} saved!`, 'success');
    };

    // =====================================================================
    // PHASE 2: BACK END TEAM FUNCTIONS (CALLS, INVENTORY, BILLING)
    // =====================================================================
    function switchBackendSubtab(subtab) {
      const map = {
        calls: 'backendCallsSubtab',
        inventory: 'inventorySubtab',
        billing: 'billingSubtab'
      };
      Object.values(map).forEach((id) => document.getElementById(id).classList.add('hidden'));
      document.getElementById(map[subtab]).classList.remove('hidden');

      ['tabBeCalls', 'tabBeInventory', 'tabBeBilling'].forEach((btnId) => {
        const b = document.getElementById(btnId);
        if (!b) return;
        b.className = 'px-4 py-2 rounded-xl text-slate-600 hover:bg-slate-100 text-xs sm:text-sm font-bold cursor-pointer';
      });
      const activeBtnMap = { calls: 'tabBeCalls', inventory: 'tabBeInventory', billing: 'tabBeBilling' };
      if (document.getElementById(activeBtnMap[subtab])) {
        document.getElementById(activeBtnMap[subtab]).className = 'px-4 py-2 rounded-xl bg-blue-600 text-white text-xs sm:text-sm font-bold cursor-pointer';
      }

      if (subtab === 'calls') {
        populateTechDropdown('beTechSelect', true);
        renderBackendStats();
        renderBackendCallsTable();
      } else if (subtab === 'inventory') {
        renderInventorySection();
      } else if (subtab === 'billing') {
        populateBillCallDropdown();
        updateBillPreview();
      }
    }

    function populateTechDropdown(selectId, includeUnassigned = false) {
      const sel = document.getElementById(selectId);
      if (!sel) return;
      const techs = appState.users.filter((u) => u.role === 'technician' && u.active !== false);
      let html = includeUnassigned ? `<option value="">-- Select Technician --</option>` : '';
      html += techs.map((t) => `<option value="${t.id}">${t.name} (${t.id})</option>`).join('');
      sel.innerHTML = html;
    }

    window.toggleBeCompanyOd = function () {
      const brand = document.getElementById('beBrand').value;
      document.getElementById('beOdWrapper').classList.toggle('hidden', !['LG', 'Godrej', 'Lloyd'].includes(brand));
    };

    window.handleBackendCreateCall = function (e) {
      e.preventDefault();
      const ticketId = `SRA-${1000 + appState.calls.length + 1}`;
      const techId = document.getElementById('beTechSelect').value;
      const wType = document.getElementById('beWarranty').value;

      const newCall = {
        id: ticketId,
        month: getCurrentMonthStr(),
        customerName: document.getElementById('beCustName').value.trim(),
        customerPhone: document.getElementById('beCustPhone').value.trim(),
        address: document.getElementById('beAddress').value.trim(),
        brand: document.getElementById('beBrand').value,
        product: document.getElementById('beProduct').value.trim(),
        model: document.getElementById('beModel').value.trim() || 'Pending Inspection',
        serial: document.getElementById('beSerial').value.trim() || 'Pending Inspection',
        companyOd: document.getElementById('beCompanyOd').value.trim(),
        warrantyType: wType,
        issue: document.getElementById('beIssue').value.trim(),
        assignedTechId: techId,
        status: techId ? 'Assigned' : 'Open',
        techRemarks: '',
        backendRemarks: '',
        paymentAmount: 0,
        paymentMode: wType === 'Warranty' ? 'Not Applicable (Warranty)' : 'Pending',
        selfAttended: false,
        createdAt: new Date().toISOString()
      };

      appState.calls.unshift(newCall);
      persistState();
      document.getElementById('backendLeadForm').reset();
      document.getElementById('beOdWrapper').classList.add('hidden');
      renderBackendStats();
      renderBackendCallsTable();
      showToast(`Call ${ticketId} created${techId ? ` & assigned to ${techId}` : ''}!`, 'success');
    };

    function renderBackendStats() {
      const grid = document.getElementById('backendStatsGrid');
      if (!grid) return;
      const total = appState.calls.length;
      const openCount = appState.calls.filter((c) => ['Open', 'Assigned', 'In Progress'].includes(c.status)).length;
      const pendingCount = appState.calls.filter((c) => c.status === 'Pending').length;
      const workDoneCount = appState.calls.filter((c) => c.status === 'Work Done').length;
      const closedCount = appState.calls.filter((c) => c.status === 'Closed').length;

      const cards = [
        { label: 'Total Calls', val: total, cls: 'bg-white border-slate-200 text-slate-900' },
        { label: 'Open / Assigned', val: openCount, cls: 'bg-blue-50 border-blue-200 text-blue-900' },
        { label: 'Pending', val: pendingCount, cls: 'bg-amber-50 border-amber-200 text-amber-900' },
        { label: 'Work Done (Verify)', val: workDoneCount, cls: 'bg-indigo-50 border-indigo-200 text-indigo-900' },
        { label: 'Closed', val: closedCount, cls: 'bg-emerald-50 border-emerald-200 text-emerald-900' }
      ];

      grid.innerHTML = cards.map((c) => `
        <div class="p-4 rounded-2xl border ${c.cls} shadow-xs">
          <p class="text-xs font-bold uppercase opacity-75">${c.label}</p>
          <p class="text-2xl font-extrabold mt-1">${c.val}</p>
        </div>
      `).join('');
    }

    window.renderBackendCallsTable = function () {
      const tbody = document.getElementById('backendCallsTbody');
      if (!tbody) return;
      const q = (document.getElementById('beSearchInput')?.value || '').trim().toLowerCase();
      const st = document.getElementById('beFilterStatus')?.value || 'ALL';

      const filtered = appState.calls.filter((c) => {
        const matchesQuery =
          !q ||
          c.id.toLowerCase().includes(q) ||
          c.customerName.toLowerCase().includes(q) ||
          c.customerPhone.includes(q) ||
          c.brand.toLowerCase().includes(q) ||
          c.product.toLowerCase().includes(q);
        if (!matchesQuery) return false;
        if (st === 'ALL') return true;
        if (st === 'OPEN_BUCKET') return ['Open', 'Assigned', 'In Progress'].includes(c.status);
        return c.status === st;
      });

      if (!filtered.length) {
        tbody.innerHTML = `<tr><td colspan="8" class="py-6 text-center text-slate-500">No calls match this filter.</td></tr>`;
        return;
      }

      tbody.innerHTML = filtered.map((c) => {
        const tech = appState.users.find((u) => u.id === c.assignedTechId);
        const statusBadge =
          c.status === 'Closed'
            ? 'bg-emerald-100 text-emerald-800'
            : c.status === 'Work Done'
            ? 'bg-indigo-100 text-indigo-800'
            : c.status === 'Pending'
            ? 'bg-amber-100 text-amber-800'
            : c.status === 'Cancelled'
            ? 'bg-rose-100 text-rose-800'
            : 'bg-blue-100 text-blue-800';

        return `
          <tr class="hover:bg-slate-50/80">
            <td class="py-3 px-3 font-mono font-bold text-slate-900 whitespace-nowrap">
              ${c.id}
              ${c.selfAttended ? '<span class="block text-[10px] font-sans font-bold text-emerald-700">Self Call</span>' : ''}
            </td>
            <td class="py-3 px-3">
              <div class="font-semibold text-slate-900">${c.customerName}</div>
              <div class="text-xs text-slate-500 font-mono">${c.customerPhone}</div>
            </td>
            <td class="py-3 px-3">
              <div class="font-semibold text-slate-800">${c.brand}</div>
              <div class="text-xs text-slate-500">${c.product}</div>
            </td>
            <td class="py-3 px-3">
              <span class="px-2 py-0.5 rounded text-xs font-semibold bg-slate-100 text-slate-800">${c.warrantyType}</span>
              ${c.companyOd ? `<div class="text-[11px] font-mono text-indigo-700 mt-0.5">OD: ${c.companyOd}</div>` : ''}
            </td>
            <td class="py-3 px-3 text-xs font-semibold text-slate-700">
              ${tech ? `${tech.name} (${tech.id})` : '<span class="text-amber-700">Unassigned</span>'}
            </td>
            <td class="py-3 px-3 whitespace-nowrap">
              <span class="px-2.5 py-1 rounded-full text-xs font-bold ${statusBadge}">${c.status}</span>
            </td>
            <td class="py-3 px-3 text-xs">
              <div class="font-bold text-slate-900">₹${Number(c.paymentAmount || 0).toFixed(0)}</div>
              <div class="text-slate-500">${c.paymentMode || '-'}</div>
            </td>
            <td class="py-3 px-3 text-right whitespace-nowrap">
              <button onclick="openBackendVerifyModal('${c.id}')" class="px-3 py-1.5 rounded-lg bg-slate-900 hover:bg-slate-800 text-white text-xs font-bold cursor-pointer">
                ${c.status === 'Work Done' ? 'Verify & Close' : 'Assign / Update'}
              </button>
            </td>
          </tr>
        `;
      }).join('');
    };

    window.openBackendVerifyModal = function (callId) {
      const call = appState.calls.find((c) => c.id === callId);
      if (!call) return;
      document.getElementById('bvCallId').value = call.id;
      document.getElementById('bvTitle').textContent = `Call ${call.id} — ${call.customerName}`;
      document.getElementById('bvSubtitle').textContent = `${call.brand} ${call.product} | Model: ${call.model || '-'} | Serial: ${call.serial || '-'}`;

      document.getElementById('bvTechSummaryText').innerHTML = `
        Status: <strong>${call.status}</strong> | Warranty: <strong>${call.warrantyType}</strong>
        ${call.companyOd ? `| OD: <strong>${call.companyOd}</strong>` : ''}<br/>
        OW Collection: <strong>₹${Number(call.paymentAmount || 0).toFixed(2)} (${call.paymentMode || '-'})</strong><br/>
        Technician Remarks: <strong>${call.techRemarks || 'No remarks yet'}</strong>
      `;

      populateTechDropdown('bvAssignTech', true);
      document.getElementById('bvAssignTech').value = call.assignedTechId || '';
      document.getElementById('bvFeedbackRemarks').value = call.backendRemarks || '';
      document.getElementById('bvFinalStatus').value = call.status === 'Work Done' ? 'Closed' : (call.status === 'Open' ? 'Assigned' : call.status);

      document.getElementById('backendVerifyModal').classList.remove('hidden');
    };

    window.handleBackendVerifySubmit = function (e) {
      e.preventDefault();
      const callId = document.getElementById('bvCallId').value;
      const idx = appState.calls.findIndex((c) => c.id === callId);
      if (idx === -1) return;

      const assignedTechId = document.getElementById('bvAssignTech').value;
      let finalStatus = document.getElementById('bvFinalStatus').value;
      if (finalStatus === 'Assigned' && !assignedTechId) {
        finalStatus = 'Open';
      }

      appState.calls[idx] = {
        ...appState.calls[idx],
        assignedTechId,
        backendRemarks: document.getElementById('bvFeedbackRemarks').value.trim(),
        status: finalStatus
      };

      persistState();
      closeModal('backendVerifyModal');
      renderBackendStats();
      renderBackendCallsTable();
      showToast(`Call ${callId} updated to "${finalStatus}".`, 'success');
    };

    // Excel (.xls) Export for Back End & Admin
    window.exportCallsToExcel = function () {
      const headers = [
        'Ticket ID', 'Month', 'Customer Name', 'Phone', 'Address', 'Brand', 'Product',
        'Model', 'Serial', 'Company OD', 'Warranty/OW/Local', 'Technician ID', 'Status',
        'OW Payment (Rs)', 'Payment Mode', 'Technician Remarks', 'Customer Feedback / Backend Remarks'
      ];

      const rows = appState.calls.map((c) => [
        c.id, c.month || '', c.customerName, c.customerPhone, c.address, c.brand, c.product,
        c.model || '', c.serial || '', c.companyOd || '', c.warrantyType, c.assignedTechId || '',
        c.status, c.paymentAmount || 0, c.paymentMode || '', c.techRemarks || '', c.backendRemarks || ''
      ]);

      const tableHtml = `
        <html xmlns:o="urn:schemas-microsoft-com:office:office" xmlns:x="urn:schemas-microsoft-com:office:excel">
        <head><meta charset="UTF-8" /></head>
        <body>
          <table border="1">
            <thead><tr>${headers.map((h) => `<th>${h}</th>`).join('')}</tr></thead>
            <tbody>
              ${rows.map((r) => `<tr>${r.map((cell) => `<td>${String(cell ?? '').replace(/</g, '&lt;')}</td>`).join('')}</tr>`).join('')}
            </tbody>
          </table>
        </body></html>
      `;

      const blob = new Blob([tableHtml], { type: 'application/vnd.ms-excel;charset=utf-8;' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `SRA_COMPANY_Calls_Report_${new Date().toISOString().slice(0, 10)}.xls`;
      a.click();
      URL.revokeObjectURL(url);
      showToast('Excel report downloaded!', 'success');
    };

    // =====================================================================
    // INVENTORY & TECHNICIAN RENTAL PARTS
    // =====================================================================
    function renderInventorySection() {
      const totalStock = appState.inventory.reduce((sum, p) => sum + Number(p.stockQty || 0), 0);
      const fromCompany = appState.inventory.filter((p) => p.source === 'Company').reduce((s, p) => s + Number(p.stockQty || 0), 0);
      const localPurchase = appState.inventory.filter((p) => p.source === 'Local Purchase').reduce((s, p) => s + Number(p.stockQty || 0), 0);
      const warrantyConsumed = appState.inventory.reduce((s, p) => s + Number(p.warrantyConsumed || 0), 0);
      const owConsumed = appState.inventory.reduce((s, p) => s + Number(p.owConsumed || 0), 0);
      const activeRentals = appState.rentals.filter((r) => r.status === 'On Rental').reduce((s, r) => s + Number(r.qty || 0), 0);

      const invCards = [
        { label: 'Available Stock', val: totalStock, cls: 'bg-blue-50 border-blue-200 text-blue-900' },
        { label: 'From Company', val: fromCompany, cls: 'bg-indigo-50 border-indigo-200 text-indigo-900' },
        { label: 'Local Purchase', val: localPurchase, cls: 'bg-slate-100 border-slate-300 text-slate-900' },
        { label: 'Warranty Consumed', val: warrantyConsumed, cls: 'bg-emerald-50 border-emerald-200 text-emerald-900' },
        { label: 'OW Consumed', val: owConsumed, cls: 'bg-amber-50 border-amber-200 text-amber-900' },
        { label: 'Tech Rental Out', val: activeRentals, cls: 'bg-purple-50 border-purple-200 text-purple-900' }
      ];

      document.getElementById('inventoryStatsGrid').innerHTML = invCards.map((c) => `
        <div class="p-4 rounded-2xl border ${c.cls}">
          <p class="text-[11px] font-bold uppercase opacity-75">${c.label}</p>
          <p class="text-2xl font-extrabold mt-1">${c.val}</p>
        </div>
      `).join('');

      const tbody = document.getElementById('inventoryTbody');
      tbody.innerHTML = appState.inventory.map((p) => `
        <tr class="hover:bg-slate-50">
          <td class="py-3 px-3 font-semibold text-slate-900">${p.name} <span class="text-xs text-slate-500 font-normal">(₹${p.unitCost})</span></td>
          <td class="py-3 px-3 text-xs font-semibold">${p.source}</td>
          <td class="py-3 px-3 font-bold text-slate-900">${p.stockQty}</td>
          <td class="py-3 px-3 text-emerald-700 font-semibold">${p.warrantyConsumed}</td>
          <td class="py-3 px-3 text-amber-700 font-semibold">${p.owConsumed}</td>
          <td class="py-3 px-3">
            <span class="px-2.5 py-0.5 rounded-full text-xs font-bold ${p.paymentStatus === 'Paid' ? 'bg-emerald-100 text-emerald-800' : 'bg-rose-100 text-rose-800'}">
              ${p.paymentStatus}
            </span>
          </td>
          <td class="py-3 px-3 text-right whitespace-nowrap space-x-1">
            <button onclick="adjustPartStock('${p.id}', 1)" class="px-2 py-1 rounded bg-slate-200 hover:bg-slate-300 text-xs font-bold cursor-pointer">+1 Stock</button>
            <button onclick="consumePart('${p.id}', 'warranty')" class="px-2 py-1 rounded bg-emerald-100 hover:bg-emerald-200 text-emerald-900 text-xs font-bold cursor-pointer">Use Warranty</button>
            <button onclick="consumePart('${p.id}', 'ow')" class="px-2 py-1 rounded bg-amber-100 hover:bg-amber-200 text-amber-900 text-xs font-bold cursor-pointer">Use OW</button>
            <button onclick="togglePartPayment('${p.id}')" class="px-2 py-1 rounded bg-blue-100 hover:bg-blue-200 text-blue-900 text-xs font-bold cursor-pointer">Toggle Due/Paid</button>
          </td>
        </tr>
      `).join('');

      // Populate Rental Dropdowns
      const partSel = document.getElementById('rentalPartSelect');
      partSel.innerHTML = appState.inventory
        .filter((p) => p.stockQty > 0)
        .map((p) => `<option value="${p.id}">${p.name} (Stock: ${p.stockQty})</option>`)
        .join('');
      populateTechDropdown('rentalTechSelect', false);

      const rentalTbody = document.getElementById('rentalTbody');
      if (!appState.rentals.length) {
        rentalTbody.innerHTML = `<tr><td colspan="6" class="py-4 text-center text-slate-500">No rental parts issued.</td></tr>`;
      } else {
        rentalTbody.innerHTML = appState.rentals.map((r) => {
          const tech = appState.users.find((u) => u.id === r.techId);
          return `
            <tr>
              <td class="py-3 px-3 font-semibold">${tech ? `${tech.name} (${tech.id})` : r.techId}</td>
              <td class="py-3 px-3">${r.partName}</td>
              <td class="py-3 px-3 font-bold">${r.qty}</td>
              <td class="py-3 px-3 text-xs text-slate-500">${r.issuedDate}</td>
              <td class="py-3 px-3">
                <span class="px-2.5 py-0.5 rounded-full text-xs font-bold ${r.status === 'On Rental' ? 'bg-amber-100 text-amber-800' : 'bg-emerald-100 text-emerald-800'}">
                  ${r.status}
                </span>
              </td>
              <td class="py-3 px-3 text-right">
                ${r.status === 'On Rental'
                  ? `<button onclick="returnRentalPart('${r.id}')" class="px-3 py-1 rounded-lg bg-emerald-600 hover:bg-emerald-700 text-white text-xs font-bold cursor-pointer">Mark Returned</button>`
                  : `<span class="text-xs text-slate-400">Returned</span>`}
              </td>
            </tr>
          `;
        }).join('');
      }
    }

    window.handleAddInventoryPart = function (e) {
      e.preventDefault();
      appState.inventory.push({
        id: `PRT-${Date.now().toString().slice(-5)}`,
        name: document.getElementById('partName').value.trim(),
        source: document.getElementById('partSource').value,
        stockQty: parseInt(document.getElementById('partStockQty').value, 10) || 0,
        warrantyConsumed: 0,
        owConsumed: 0,
        unitCost: parseFloat(document.getElementById('partCost').value) || 0,
        paymentStatus: 'Due'
      });
      persistState();
      document.getElementById('addPartForm').reset();
      renderInventorySection();
      showToast('Part added to inventory!', 'success');
    };

    window.adjustPartStock = function (partId, delta) {
      const p = appState.inventory.find((item) => item.id === partId);
      if (!p) return;
      p.stockQty = Math.max(0, Number(p.stockQty) + delta);
      persistState();
      renderInventorySection();
    };

    window.consumePart = function (partId, mode) {
      const p = appState.inventory.find((item) => item.id === partId);
      if (!p || p.stockQty <= 0) {
        showToast('Insufficient stock to consume!', 'error');
        return;
      }
      p.stockQty -= 1;
      if (mode === 'warranty') p.warrantyConsumed += 1;
      else p.owConsumed += 1;
      persistState();
      renderInventorySection();
      showToast(`1 unit logged under ${mode.toUpperCase()} consumption.`, 'success');
    };

    window.togglePartPayment = function (partId) {
      const p = appState.inventory.find((item) => item.id === partId);
      if (!p) return;
      p.paymentStatus = p.paymentStatus === 'Paid' ? 'Due' : 'Paid';
      persistState();
      renderInventorySection();
    };

    window.handleIssueRentalPart = function (e) {
      e.preventDefault();
      const partId = document.getElementById('rentalPartSelect').value;
      const techId = document.getElementById('rentalTechSelect').value;
      const qty = parseInt(document.getElementById('rentalQtyInput').value, 10) || 1;
      const part = appState.inventory.find((p) => p.id === partId);
      if (!part || part.stockQty < qty) {
        showToast('Not enough stock available for rental!', 'error');
        return;
      }
      part.stockQty -= qty;
      appState.rentals.unshift({
        id: `RNT-${Date.now().toString().slice(-5)}`,
        techId,
        partId,
        partName: part.name,
        qty,
        issuedDate: new Date().toISOString().slice(0, 10),
        status: 'On Rental'
      });
      persistState();
      renderInventorySection();
      showToast(`Issued ${qty}x ${part.name} to ${techId} on rental.`, 'success');
    };

    window.returnRentalPart = function (rentalId) {
      const r = appState.rentals.find((item) => item.id === rentalId);
      if (!r || r.status !== 'On Rental') return;
      r.status = 'Returned';
      const part = appState.inventory.find((p) => p.id === r.partId);
      if (part) part.stockQty += Number(r.qty || 0);
      persistState();
      renderInventorySection();
      showToast('Rental part returned to stock.', 'success');
    };

    // =====================================================================
    // GST BILL & QUOTATION GENERATOR
    // =====================================================================
    function populateBillCallDropdown() {
      const sel = document.getElementById('billCallSelect');
      if (!sel) return;
      sel.innerHTML = `<option value="">-- Manual Entry --</option>` + appState.calls.map(
        (c) => `<option value="${c.id}">${c.id} — ${c.customerName} (${c.brand} ${c.product})</option>`
      ).join('');
    }

    window.loadCallIntoBill = function () {
      const callId = document.getElementById('billCallSelect').value;
      const call = appState.calls.find((c) => c.id === callId);
      if (!call) return;
      document.getElementById('billCustName').value = call.customerName || '';
      document.getElementById('billCustPhone').value = call.customerPhone || '';
      document.getElementById('billCustAddr').value = call.address || '';
      document.getElementById('billItemDesc').value = `${call.brand} ${call.product} (Model: ${call.model || '-'}) — ${call.techRemarks || call.issue}`;
      if (call.paymentAmount > 0) {
        document.getElementById('billItemRate').value = call.paymentAmount;
      }
      updateBillPreview();
    };

    window.updateBillPreview = function () {
      const s = appState.settings;
      const docType = document.getElementById('docTypeSelect')?.value || 'TAX INVOICE (GST BILL)';
      const custName = document.getElementById('billCustName')?.value || 'Customer';
      const custPhone = document.getElementById('billCustPhone')?.value || '-';
      const custAddr = document.getElementById('billCustAddr')?.value || '-';
      const gstRate = parseFloat(document.getElementById('billGstRate')?.value || '18');
      const svcAmt = parseFloat(document.getElementById('billServiceCharge')?.value || '0') || 0;
      const itemAmt = parseFloat(document.getElementById('billItemRate')?.value || '0') || 0;
      const desc = document.getElementById('billItemDesc')?.value || 'Service / Spare Part';

      const subtotal = svcAmt + itemAmt;
      const taxAmt = (subtotal * gstRate) / 100;
      const grandTotal = subtotal + taxAmt;

      document.getElementById('prevCompanyName').textContent = s.companyName;
      document.getElementById('prevCompanyTag').textContent = s.workDetails;
      document.getElementById('prevCompanyAddr').textContent = `Office: ${s.office} | Contact: ${s.contact} | Prop: ${s.proprietor}`;
      document.getElementById('prevGstNumber').textContent = s.gstin;
      document.getElementById('prevDocTitle').textContent = docType;
      document.getElementById('prevDocDate').textContent = new Date().toLocaleDateString('en-IN');

      document.getElementById('prevCustName').textContent = custName;
      document.getElementById('prevCustPhone').textContent = `Phone: ${custPhone}`;
      document.getElementById('prevCustAddr').textContent = custAddr;
      document.getElementById('prevItemDesc').textContent = desc;
      document.getElementById('prevItemAmt').textContent = `₹${itemAmt.toLocaleString('en-IN', { minimumFractionDigits: 2 })}`;
      document.getElementById('prevServiceAmt').textContent = `₹${svcAmt.toLocaleString('en-IN', { minimumFractionDigits: 2 })}`;
      document.getElementById('prevSubtotal').textContent = `₹${subtotal.toLocaleString('en-IN', { minimumFractionDigits: 2 })}`;
      document.getElementById('prevTaxLabel').textContent = `GST (${gstRate}%)`;
      document.getElementById('prevTaxAmt').textContent = `₹${taxAmt.toLocaleString('en-IN', { minimumFractionDigits: 2 })}`;
      document.getElementById('prevGrandTotal').textContent = `₹${grandTotal.toLocaleString('en-IN', { minimumFractionDigits: 2 })}`;
    };

    // =====================================================================
    // PHASE 3: ADMIN (SOHAIBSRA) ANALYTICS, EMPLOYEES & SETTINGS
    // =====================================================================
    function switchAdminSubtab(subtab) {
      const analytics = document.getElementById('adminAnalyticsSubtab');
      const employees = document.getElementById('adminEmployeesSubtab');
      const settings = document.getElementById('adminSettingsSubtab');
      const backendPanel = document.getElementById('backendPanel');

      analytics.classList.add('hidden');
      employees.classList.add('hidden');
      settings.classList.add('hidden');
      backendPanel.classList.add('hidden');

      if (subtab === 'analytics') {
        analytics.classList.remove('hidden');
        renderAdminAnalytics();
      } else if (subtab === 'employees') {
        employees.classList.remove('hidden');
        renderEmployeesTable();
      } else if (subtab === 'settings') {
        settings.classList.remove('hidden');
        loadSettingsForm();
      } else if (subtab === 'backend_calls') {
        backendPanel.classList.remove('hidden');
        document.getElementById('backendCallsSubtab').classList.remove('hidden');
        document.getElementById('inventorySubtab').classList.add('hidden');
        document.getElementById('billingSubtab').classList.add('hidden');
        populateTechDropdown('beTechSelect', true);
        renderBackendStats();
        renderBackendCallsTable();
      } else if (subtab === 'inventory') {
        backendPanel.classList.remove('hidden');
        document.getElementById('backendCallsSubtab').classList.add('hidden');
        document.getElementById('inventorySubtab').classList.remove('hidden');
        document.getElementById('billingSubtab').classList.add('hidden');
        renderInventorySection();
      } else if (subtab === 'billing') {
        backendPanel.classList.remove('hidden');
        document.getElementById('backendCallsSubtab').classList.add('hidden');
        document.getElementById('inventorySubtab').classList.add('hidden');
        document.getElementById('billingSubtab').classList.remove('hidden');
        populateBillCallDropdown();
        updateBillPreview();
      }
    }

    function renderAdminAnalytics() {
      const totalRevenue = appState.calls.reduce((sum, c) => sum + Number(c.paymentAmount || 0), 0);
      const partsPurchaseCost = appState.inventory.reduce((sum, p) => {
        const totalUnits = Number(p.stockQty || 0) + Number(p.warrantyConsumed || 0) + Number(p.owConsumed || 0);
        return sum + totalUnits * Number(p.unitCost || 0);
      }, 0);
      const consumedPartsCost = appState.inventory.reduce((sum, p) => {
        return sum + (Number(p.warrantyConsumed || 0) + Number(p.owConsumed || 0)) * Number(p.unitCost || 0);
      }, 0);
      const netProfitLoss = totalRevenue - consumedPartsCost;

      document.getElementById('adminFinancialGrid').innerHTML = `
        <div class="p-5 rounded-2xl bg-white border border-slate-200 shadow-xs">
          <p class="text-xs font-bold uppercase text-slate-500">OW &amp; Service Collection</p>
          <p class="text-2xl font-extrabold text-emerald-700 mt-1">₹${totalRevenue.toLocaleString('en-IN')}</p>
        </div>
        <div class="p-5 rounded-2xl bg-white border border-slate-200 shadow-xs">
          <p class="text-xs font-bold uppercase text-slate-500">Total Inventory Value</p>
          <p class="text-2xl font-extrabold text-blue-700 mt-1">₹${partsPurchaseCost.toLocaleString('en-IN')}</p>
        </div>
        <div class="p-5 rounded-2xl bg-white border border-slate-200 shadow-xs">
          <p class="text-xs font-bold uppercase text-slate-500">Consumed Parts Cost</p>
          <p class="text-2xl font-extrabold text-amber-700 mt-1">₹${consumedPartsCost.toLocaleString('en-IN')}</p>
        </div>
        <div class="p-5 rounded-2xl bg-white border border-slate-200 shadow-xs">
          <p class="text-xs font-bold uppercase text-slate-500">Estimated Net P&amp;L</p>
          <p class="text-2xl font-extrabold ${netProfitLoss >= 0 ? 'text-emerald-700' : 'text-rose-700'} mt-1">
            ${netProfitLoss >= 0 ? '+' : ''}₹${netProfitLoss.toLocaleString('en-IN')}
          </p>
        </div>
      `;

      const brandGroups = {};
      appState.calls.forEach((c) => {
        const key = c.brand || 'Other';
        if (!brandGroups[key]) brandGroups[key] = { count: 0, revenue: 0, ods: [] };
        brandGroups[key].count += 1;
        brandGroups[key].revenue += Number(c.paymentAmount || 0);
        if (c.companyOd) brandGroups[key].ods.push(c.companyOd);
      });

      document.getElementById('brandAnalyticsList').innerHTML = Object.entries(brandGroups).map(([brand, info]) => `
        <div class="p-3.5 rounded-xl bg-slate-50 border border-slate-200 flex items-center justify-between gap-3">
          <div>
            <p class="font-bold text-slate-900 text-sm">${brand} <span class="text-xs font-semibold text-blue-700">(${info.count} calls)</span></p>
            <p class="text-xs text-slate-500 font-mono">${info.ods.length ? `ODs: ${info.ods.join(', ')}` : 'No OD logged'}</p>
          </div>
          <span class="font-extrabold text-slate-900 text-sm">₹${info.revenue.toLocaleString('en-IN')}</span>
        </div>
      `).join('');

      document.getElementById('profitLossBreakdown').innerHTML = `
        <div class="flex justify-between py-2 border-b border-slate-100">
          <span class="text-slate-600">Total Calls Handled</span>
          <span class="font-bold text-slate-900">${appState.calls.length}</span>
        </div>
        <div class="flex justify-between py-2 border-b border-slate-100">
          <span class="text-slate-600">Gross Service &amp; OW Collection</span>
          <span class="font-bold text-emerald-700">₹${totalRevenue.toLocaleString('en-IN')}</span>
        </div>
        <div class="flex justify-between py-2 border-b border-slate-100">
          <span class="text-slate-600">Less: Consumed Spares Cost</span>
          <span class="font-bold text-rose-700">- ₹${consumedPartsCost.toLocaleString('en-IN')}</span>
        </div>
        <div class="flex justify-between py-3 text-base font-extrabold">
          <span class="text-slate-900">Net Operating Margin</span>
          <span class="${netProfitLoss >= 0 ? 'text-emerald-700' : 'text-rose-700'}">₹${netProfitLoss.toLocaleString('en-IN')}</span>
        </div>
      `;
    }

    window.handleCreateEmployee = function (e) {
      e.preventDefault();
      if (!currentUser || currentUser.role !== 'admin') return;
      const loginId = document.getElementById('empLoginId').value.trim().toUpperCase();
      if (appState.users.some((u) => u.id.toUpperCase() === loginId)) {
        showToast(`User ID "${loginId}" already exists!`, 'error');
        return;
      }

      appState.users.push({
        id: loginId,
        name: document.getElementById('empName').value.trim(),
        role: document.getElementById('empRole').value,
        phone: document.getElementById('empPhone').value.trim(),
        password: document.getElementById('empPassword').value,
        active: true
      });
      persistState();
      document.getElementById('createEmployeeForm').reset();
      renderEmployeesTable();
      showToast(`Employee ID ${loginId} created!`, 'success');
    };

    function renderEmployeesTable() {
      const tbody = document.getElementById('employeesTbody');
      tbody.innerHTML = appState.users.map((u) => `
        <tr>
          <td class="py-3 px-3 font-mono font-bold text-slate-900">${u.id}</td>
          <td class="py-3 px-3 font-semibold">${u.name}</td>
          <td class="py-3 px-3 capitalize">${u.role === 'technician' ? 'Field Technician' : u.role === 'backend' ? 'Back End Team' : 'Admin (Owner)'}</td>
          <td class="py-3 px-3 font-mono text-xs">${u.phone}</td>
          <td class="py-3 px-3 font-mono text-xs">${u.password}</td>
          <td class="py-3 px-3">
            <span class="px-2 py-0.5 rounded-full text-xs font-bold ${u.active !== false ? 'bg-emerald-100 text-emerald-800' : 'bg-rose-100 text-rose-800'}">
              ${u.active !== false ? 'Active' : 'Disabled'}
            </span>
          </td>
          <td class="py-3 px-3 text-right">
            ${u.id !== 'SOHAIBSRA'
              ? `<button onclick="toggleEmployeeStatus('${u.id}')" class="px-3 py-1 rounded-lg bg-slate-200 hover:bg-slate-300 text-xs font-bold cursor-pointer">
                   ${u.active !== false ? 'Disable' : 'Enable'}
                 </button>`
              : '<span class="text-xs text-slate-400">Owner Lock</span>'}
          </td>
        </tr>
      `).join('');
    }

    window.toggleEmployeeStatus = function (userId) {
      const u = appState.users.find((item) => item.id === userId);
      if (!u || u.id === 'SOHAIBSRA') return;
      u.active = u.active === false ? true : false;
      persistState();
      renderEmployeesTable();
    };

    function loadSettingsForm() {
      const s = appState.settings;
      document.getElementById('cfgCentreName').value = s.companyName;
      document.getElementById('cfgProprietor').value = s.proprietor;
      document.getElementById('cfgOffice').value = s.office;
      document.getElementById('cfgHelpline').value = s.contact;
      document.getElementById('cfgMaskedCaller').value = s.maskedCallerId;
      document.getElementById('cfgGstin').value = s.gstin;
      document.getElementById('cfgWorkDetails').value = s.workDetails;
    }

    window.handleSaveCompanySettings = function (e) {
      e.preventDefault();
      appState.settings = {
        companyName: document.getElementById('cfgCentreName').value.trim(),
        proprietor: document.getElementById('cfgProprietor').value.trim(),
        office: document.getElementById('cfgOffice').value.trim(),
        contact: document.getElementById('cfgHelpline').value.trim(),
        maskedCallerId: document.getElementById('cfgMaskedCaller').value.trim(),
        gstin: document.getElementById('cfgGstin').value.trim(),
        workDetails: document.getElementById('cfgWorkDetails').value.trim()
      };
      persistState();
      renderCustomerPortal();
      showToast('Service Centre settings saved!', 'success');
    };

    // =====================================================================
    // FIREBASE FIRESTORE REAL-TIME SYNC SETUP
    // =====================================================================
    function setSyncBadge(isLive, labelText) {
      const btn = document.getElementById('syncStatusBtn');
      const dot = document.getElementById('syncDot');
      const label = document.getElementById('syncLabel');
      if (!btn || !dot || !label) return;
      if (isLive) {
        btn.className = 'inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold border bg-emerald-50 text-emerald-800 border-emerald-200 transition cursor-pointer';
        dot.className = 'w-2 h-2 rounded-full bg-emerald-500';
      } else {
        btn.className = 'inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold border bg-amber-50 text-amber-800 border-amber-200 transition cursor-pointer';
        dot.className = 'w-2 h-2 rounded-full bg-amber-500';
      }
      label.textContent = labelText;
    }

    window.openFirebaseModal = function () {
      const saved = localStorage.getItem(FB_CONFIG_KEY) || '';
      document.getElementById('firebaseConfigInput').value = saved;
      document.getElementById('firebaseModal').classList.remove('hidden');
    };

    async function connectFirebaseFromJson(jsonStr, showFeedback = false) {
      if (!jsonStr) return false;
      try {
        const cfg = JSON.parse(jsonStr);
        if (!cfg.apiKey || !cfg.projectId) throw new Error('Missing apiKey or projectId');

        if (firestoreUnsubscribe) {
          firestoreUnsubscribe();
          firestoreUnsubscribe = null;
        }
        for (const existing of getApps()) {
          await deleteApp(existing);
        }

        const fbApp = initializeApp(cfg);
        const auth = getAuth(fbApp);
        const db = getFirestore(fbApp);

        await signInAnonymously(auth);
        const docRef = doc(db, 'sraServiceCentre', 'mainState');

        window.__sraFirestoreSave = async (stateObj) => {
          try {
            await setDoc(docRef, { payload: JSON.stringify(stateObj), updatedAt: Date.now() }, { merge: true });
          } catch (err) {
            console.warn('Firestore write error:', err);
          }
        };

        const snap = await getDoc(docRef);
        if (!snap.exists() || !snap.data()?.payload) {
          await window.__sraFirestoreSave(appState);
        }

        firestoreUnsubscribe = onSnapshot(docRef, (snapshot) => {
          if (!snapshot.exists() || !snapshot.data()?.payload) return;
          try {
            const remoteState = JSON.parse(snapshot.data().payload);
            isRemoteUpdating = true;
            appState = remoteState;
            localStorage.setItem(STORAGE_KEY, JSON.stringify(appState));
            renderCustomerPortal();
            if (currentUser) {
              if (currentUser.role === 'technician') renderTechnicianPanel();
              if (currentUser.role === 'backend') {
                renderBackendStats();
                renderBackendCallsTable();
              }
              if (currentUser.role === 'admin') renderAdminAnalytics();
            }
          } finally {
            isRemoteUpdating = false;
          }
        });

        setSyncBadge(true, 'Firebase Live Sync');
        if (showFeedback) showToast('Connected to Firebase Live Sync!', 'success');
        return true;
      } catch (err) {
        setSyncBadge(false, 'Local Storage Mode');
        if (showFeedback) showToast(`Firebase error: ${err.message}`, 'error');
        return false;
      }
    }

    window.saveAndConnectFirebase = async function () {
      const raw = document.getElementById('firebaseConfigInput').value.trim();
      const ok = await connectFirebaseFromJson(raw, true);
      if (ok) {
        localStorage.setItem(FB_CONFIG_KEY, raw);
        closeModal('firebaseModal');
      }
    };

    window.disconnectFirebaseSync = async function () {
      localStorage.removeItem(FB_CONFIG_KEY);
      window.__sraFirestoreSave = null;
      if (firestoreUnsubscribe) {
        firestoreUnsubscribe();
        firestoreUnsubscribe = null;
      }
      for (const existing of getApps()) {
        await deleteApp(existing);
      }
      setSyncBadge(false, 'Local Storage Mode');
      closeModal('firebaseModal');
      showToast('Switched to Local Storage mode.', 'info');
    };

    // Initial Boot
    renderCustomerPortal();
    switchPortal(getRequestedPortal());
    setSyncBadge(false, 'Local Storage Mode');

    const savedFb = localStorage.getItem(FB_CONFIG_KEY);
    if (savedFb) {
      connectFirebaseFromJson(savedFb, false);
    }

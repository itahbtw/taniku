      // ============ ACCOUNT & SYNC (per-record merge) ============
      let syncing = false;
      let syncTimer = null;

      let refreshingToken = null;

      async function refreshSession() {
        if (!state.auth || !state.auth.refreshToken) return false;
        if (!refreshingToken) {
          refreshingToken = apiRequest(
            "/auth.php",
            { action: "refresh", refreshToken: state.auth.refreshToken },
            "POST",
            true,
          )
            .then((response) => {
              state.auth.token = response.token;
              state.auth.refreshToken =
                response.refreshToken || state.auth.refreshToken;
              kvSet(AUTH_KEY, JSON.stringify(state.auth));
              return true;
            })
            .catch(() => false)
            .finally(() => {
              refreshingToken = null;
            });
        }
        return refreshingToken;
      }

      async function apiRequest(path, payload, method, skipRefresh) {
        if (!API_BASE) throw new Error("Alamat server belum dikonfigurasi");
        const headers = { Accept: "application/json" };
        if (state.auth && state.auth.token) {
          // InfinityFree membuang header Authorization, pakai header custom.
          headers["X-Taniku-Token"] = state.auth.token;
          headers.Authorization = "Bearer " + state.auth.token;
        }
        const options = { method: method || (payload ? "POST" : "GET"), headers };
        if (payload) {
          headers["Content-Type"] = "application/json";
          options.body = JSON.stringify(payload);
        }
        const controller = new AbortController();
        const timer = setTimeout(() => controller.abort(), 15000);
        let response;
        try {
          response = await fetch(API_BASE + path, {
            ...options,
            signal: controller.signal,
          });
        } catch (e) {
          clearTimeout(timer);
          throw new Error("Tidak dapat terhubung ke server");
        }
        clearTimeout(timer);
        const contentType = response.headers.get("content-type") || "";
        if (contentType.indexOf("json") === -1) {
          const error = new Error("Sesi server berakhir, memuat ulang…");
          error.code = "INVALID_RESPONSE";
          throw error;
        }
        let json;
        try {
          json = await response.json();
        } catch (e) {
          const error = new Error("Respons server tidak valid");
          error.code = "INVALID_RESPONSE";
          throw error;
        }
        if (!response.ok || json.ok === false) {
          applyServerTime(json);
          if (json.code === "UNAUTHORIZED" && !skipRefresh && state.auth) {
            const refreshed = await refreshSession();
            if (refreshed) {
              return apiRequest(path, payload, method, true);
            }
          }
          const error = new Error(json.message || "Permintaan gagal (" + response.status + ")");
          error.code = json.code;
          error.status = response.status;
          throw error;
        }
        applyServerTime(json);
        return json;
      }

      function updateSyncIndicator(status, message) {
        if (message) state.syncMessage = message;
        const button = document.getElementById("accountButton");
        if (button) {
          button.title = state.syncMessage || "Akun dan Sinkronisasi";
        }
        const text = document.getElementById("syncStatusText");
        if (text) text.textContent = state.syncMessage || "Belum disinkronisasi";
      }

      // Avatar header: huruf awal email saat masuk, ikon orang saat tamu.
      function renderAccountAvatar() {
        const initial = document.getElementById("accountInitial");
        const icon = document.getElementById("accountIcon");
        if (!initial || !icon) return;
        const email = state.auth && state.auth.email ? String(state.auth.email) : "";
        if (email) {
          initial.textContent = email.charAt(0).toUpperCase();
          initial.hidden = false;
          icon.style.display = "none";
        } else {
          initial.hidden = true;
          icon.style.display = "";
        }
      }

      function scheduleSync() {
        if (isOfflineFallback()) {
          updateSyncIndicator("pending", "Offline — data tersimpan di perangkat");
          return;
        }
        if (!state.auth || !API_BASE) {
          updateSyncIndicator("pending", "Data tersimpan lokal");
          return;
        }
        if (typeof navigator !== "undefined" && navigator.onLine === false) {
          updateSyncIndicator("pending", "Offline — akan disinkronisasi saat online");
          return;
        }
        clearTimeout(syncTimer);
        syncTimer = setTimeout(() => syncNow(), 1500);
      }

      function mergeData(base, local, remote) {
        const result = emptyData();
        const mergedMeta = {};
        const baseData = base && base.data ? base.data : emptyData();
        const baseMeta = (base && base.meta) || {};
        const remoteData = (remote && remote.data) ? remote.data : remote || {};

        COLLECTIONS.forEach((key) => {
          if (!Array.isArray(result[key])) result[key] = [];
          const baseMap = mapOf(baseData[key], key);
          const localMap = mapOf(local[key], key);
          const remoteMap = mapOf(remoteData[key], key);
          const uids = new Set([
            ...baseMap.keys(),
            ...localMap.keys(),
            ...remoteMap.keys(),
          ]);

          uids.forEach((uid) => {
            const b = Number((baseMeta[uid] && baseMeta[uid].u) || 0);
            const l = Number((state.meta[uid] && state.meta[uid].u) || 0);
            const r = Number(
              (remote.meta && remote.meta[uid] && remote.meta[uid].u) || 0
            );
            const localChanged = l > b;
            const remoteChanged = r > b;

            const localMeta = state.meta[uid] || {};
            const remoteMeta = (remote.meta && remote.meta[uid]) || {};
            const localDeleted = !!localMeta.d;
            const remoteDeleted = !!remoteMeta.d;

            if (localChanged && remoteChanged && (localDeleted || remoteDeleted)) {
              const winner =
                l === r
                  ? deviceId() >= String(remote.deviceId || "") ? "local" : "remote"
                  : l > r ? "local" : "remote";
              const winMeta = winner === "local" ? localMeta : remoteMeta;
              if (winMeta.d && winMeta.rec) {
                mergedMeta[uid] = {
                  u: Math.max(b, l, r),
                  d: 1,
                  rec: clone(winMeta.rec),
                  f: {},
                };
              } else if (winner === "local" && localMap.has(uid)) {
                result[key].push(clone(localMap.get(uid)));
                mergedMeta[uid] = { u: Math.max(b, l, r), d: 0, f: clone(localMeta.f || {}) };
              } else if (remoteMap.has(uid)) {
                result[key].push(clone(remoteMap.get(uid)));
                mergedMeta[uid] = { u: Math.max(b, l, r), d: 0, f: clone(remoteMeta.f || {}) };
              }
              return;
            }

            if (localChanged && remoteChanged && !localDeleted && !remoteDeleted) {
              const localRow = localMap.get(uid) || {};
              const remoteRow = remoteMap.get(uid) || {};
              const baseRow = baseMap.get(uid) || {};
              const localFields = localMeta.f || {};
              const remoteFields = remoteMeta.f || {};
              const fields = new Set([
                ...Object.keys(baseRow),
                ...Object.keys(localRow),
                ...Object.keys(remoteRow),
              ]);
              const row = { id: Number(String(uid).split(":")[1]) };
              const mergedFields = {};
              fields.forEach((field) => {
                if (field === "id") return;
                const lf = Number(localFields[field] || 0);
                const rf = Number(remoteFields[field] || 0);
                let value;
                if (lf > rf) value = localRow[field];
                else if (rf > lf) value = remoteRow[field];
                else if (Object.prototype.hasOwnProperty.call(localRow, field))
                  value = localRow[field];
                else if (Object.prototype.hasOwnProperty.call(remoteRow, field))
                  value = remoteRow[field];
                else value = baseRow[field];
                if (value !== undefined) row[field] = clone(value);
                mergedFields[field] = Math.max(lf, rf);
              });
              result[key].push(row);
              mergedMeta[uid] = { u: Math.max(b, l, r), d: 0, f: mergedFields };
              return;
            }

            let source;
            if (localChanged) source = "local";
            else if (remoteChanged) source = "remote";
            else source = localMap.has(uid)
              ? "local"
              : remoteMap.has(uid)
                ? "remote"
                : "base";

            const chosen =
              source === "local" ? localMap.get(uid) :
              source === "remote" ? remoteMap.get(uid) :
              baseMap.get(uid);
            const deleted =
              source === "local"
                ? localDeleted
                : source === "remote"
                  ? remoteDeleted
                  : false;

            if (chosen && !deleted) result[key].push(clone(chosen));
            if (deleted) {
              const winMeta = source === "local" ? localMeta : remoteMeta;
              mergedMeta[uid] = {
                u: Math.max(b, l, r),
                d: 1,
                rec: clone(winMeta.rec || chosen || {}),
                f: {},
              };
            } else {
              const winFields =
                source === "local" ? localMeta.f : source === "remote" ? remoteMeta.f : {};
              mergedMeta[uid] = {
                u: Math.max(b, l, r),
                d: 0,
                f: clone(winFields || {}),
              };
            }
          });
        });
        return { data: result, meta: mergedMeta };
      }

      function applyMerged(merged, version, remote) {
        const newData = normalizeDataShape(merged.data);
        // Cek apakah data benar-benar berubah; jika tidak, skip re-render
        // agar scroll position dan chart tidak terganggu.
        const changed = stableStringify(state.data) !== stableStringify(newData);
        state.data = newData;
        state.meta = merged.meta;
        state.savedData = clone(state.data);
        // Pertahankan musim yang dipilih jika masih aktif; jangan reset tiap sync.
        const validMusimIds = new Set(
          (newData.musimTanam || [])
            .filter(
              (m) =>
                m.status === "aktif" &&
                (newData.lahan || []).some((l) => Number(l.id) === Number(m.lahanId)),
            )
            .map((m) => Number(m.id)),
        );
        if (
          state.selectedMusimId != null &&
          validMusimIds.has(Number(state.selectedMusimId))
        ) {
          kvSet("taniku_active_musim", String(state.selectedMusimId));
        } else {
          state.selectedMusimId = null;
          kvRemove("taniku_active_musim");
        }
        kvSet(STORAGE_KEY, JSON.stringify(state.data));
        kvSet(META_KEY, JSON.stringify(state.meta));
        kvSet(DATA_SAVED_AT_KEY, String(Date.now()));
        // Simpan snapshot server terakhir sebagai base. Dengan begitu
        // perubahan lokal yang belum terkirim tetap terdeteksi (dan dicoba
        // lagi), sedangkan data yang hanya datang dari server tidak dianggap
        // sebagai perubahan lokal.
        if (remote) {
          state.base = {
            version: version,
            data: normalizeDataShape(clone(remote.data || emptyData())),
            meta: clone(remote.meta || {}),
          };
          kvSet(BASE_KEY, JSON.stringify(state.base));
        }
        saveOfflineSnapshot();
        if (changed) {
          // Simpan scroll position sebelum re-render
          const scrollY = window.scrollY || document.documentElement.scrollTop || 0;
          renderCurrentPage();
          // Pulihkan scroll position setelah re-render (double rAF + fallback)
          const restoreScroll = () => { try { window.scrollTo(0, scrollY); } catch (e) {} };
          requestAnimationFrame(() => requestAnimationFrame(restoreScroll));
          setTimeout(restoreScroll, 50);
          setTimeout(restoreScroll, 150);
        }
      }

      function renderCurrentPage() {
        try {
          navigate(state.currentPage || "home", true);
        } catch (e) {}
      }

      function computeChangesFor(data, meta, base) {
        const baseMeta = (base && base.meta) || {};
        const changes = [];
        const records = data || emptyData();
        const metadata = meta || {};

        // Pastikan setiap catatan lokal punya metadata, termasuk data yang
        // dibuat oleh versi aplikasi lama.
        COLLECTIONS.forEach((key) => {
          (records[key] || []).forEach((row) => {
            const uid = uidOf(key, row.id);
            if (metadata[uid] && !metadata[uid].d) return;
            const now = serverNow();
            const fields = {};
            Object.keys(row).forEach((field) => {
              if (field !== "id") fields[field] = now;
            });
            metadata[uid] = { u: now, d: 0, f: fields };
          });
        });

        Object.keys(metadata).forEach((uid) => {
          const current = metadata[uid] || {};
          const previous = baseMeta[uid] || {};
          const changed =
            current.u !== previous.u ||
            !!current.d !== !!previous.d ||
            JSON.stringify(current.f || {}) !== JSON.stringify(previous.f || {});
          if (!changed) return;
          const parts = String(uid).split(":");
          const key = parts[0];
          const id = Number(parts[1]);
          if (!COLLECTIONS.includes(key) || !id) return;
          const record = current.d
            ? current.rec
            : (records[key] || []).find((row) => row.id === id);
          if (!record) return;
          changes.push({
            uid,
            key,
            id,
            d: current.d ? 1 : 0,
            rec: clone(record),
            f: clone(current.f || {}),
          });
        });
        return changes;
      }

      function computeChanges() {
        return computeChangesFor(state.data, state.meta, state.base);
      }

      // Terapkan perubahan yang dibuat saat offline (di halaman fallback)
      // ke state halaman online. Tanpa ini, hasil edit offline tetap
      // tersimpan di perangkat tetapi tidak pernah terkirim ke server karena
      // halaman online dan fallback memakai origin yang berbeda.
      function adoptOfflineChanges(snapshot) {
        if (!snapshot || !snapshot.data || !snapshot.base) return 0;
        const snapshotUserId =
          snapshot.auth && snapshot.auth.userId
            ? String(snapshot.auth.userId)
            : "";
        const stateUserId =
          state.auth && state.auth.userId ? String(state.auth.userId) : "";
        // Jangan mencampur data tamu dengan data akun (atau akun berbeda).
        if (snapshotUserId !== stateUserId) return 0;
        const snapshotMeta =
          snapshot.meta && typeof snapshot.meta === "object"
            ? clone(snapshot.meta)
            : {};
        const changes = computeChangesFor(
          snapshot.data,
          snapshotMeta,
          snapshot.base,
        );
        let applied = 0;
        changes.forEach((change) => {
          const snapshotEntry = snapshotMeta[change.uid] || {};
          const currentEntry = state.meta[change.uid] || {};
          const snapshotU = Number(snapshotEntry.u) || 0;
          const currentU = Number(currentEntry.u) || 0;
          // Jangan timpa perubahan yang lebih baru di halaman online.
          if (snapshotU < currentU) return;
          if (change.d) {
            state.data[change.key] = (state.data[change.key] || []).filter(
              (row) => row.id !== change.id,
            );
          } else {
            const list = state.data[change.key] || (state.data[change.key] = []);
            const index = list.findIndex((row) => row.id === change.id);
            if (index >= 0) list[index] = clone(change.rec);
            else list.push(clone(change.rec));
          }
          state.meta[change.uid] = clone(snapshotEntry);
          applied++;
        });
        if (applied === 0) return 0;

        state.data = normalizeDataShape(state.data);
        state.savedData = clone(state.data);
        const currentVersion = Number(state.base && state.base.version) || 0;
        const snapshotVersion = Number(snapshot.base.version) || 0;
        // Base offline adalah keadaan server sebelum edit offline. Pakai bila
        // lebih baru agar perubahan tadi terdeteksi sebagai perubahan lokal.
        if (
          snapshot.base.data &&
          (snapshotVersion > currentVersion || currentVersion === 0)
        ) {
          state.base = {
            version: snapshotVersion,
            data: normalizeDataShape(clone(snapshot.base.data)),
            meta: clone(snapshot.base.meta || {}),
          };
        }
        kvSet(STORAGE_KEY, JSON.stringify(state.data));
        kvSet(META_KEY, JSON.stringify(state.meta));
        kvSet(BASE_KEY, JSON.stringify(state.base));
        return applied;
      }

      function adoptNativeOfflineEdits() {
        if (isOfflineFallback()) return 0;
        return adoptOfflineChanges(loadNativeSnapshot());
      }

      async function pushData(baseVersion, providedChanges) {
        const changes = providedChanges || computeChanges();

        const response = await apiRequest("/sync.php", {
          baseVersion: baseVersion,
          changes: changes,
          deviceId: deviceId(),
        }, "POST");
        const serverU = response.serverTime
          ? response.serverTime * 1000
          : serverNow();
        const nextMeta = clone(state.meta);
        changes.forEach((change) => {
          const entry = nextMeta[change.uid] || {};
          if (change.d) {
            nextMeta[change.uid] = { u: serverU, d: 1, rec: change.rec, f: {} };
          } else {
            const fields = {};
            Object.keys(change.rec).forEach((field) => {
              if (field !== "id") fields[field] = serverU;
            });
            nextMeta[change.uid] = { u: serverU, d: 0, f: fields };
          }
        });
        state.meta = nextMeta;
        kvSet(META_KEY, JSON.stringify(state.meta));
        state.base = {
          version: response.version,
          data: clone(state.data),
          meta: clone(nextMeta),
        };
        kvSet(BASE_KEY, JSON.stringify(state.base));
        saveOfflineSnapshot();
      }

      async function syncNow(retries, manual) {
        if (isOfflineFallback()) {
          if (manual) {
            showToast("Mode offline — perubahan akan disinkronkan saat online");
          }
          return;
        }
        if (state.authBusy) return;
        if (syncing || !state.auth || !API_BASE) return;
        if (typeof navigator !== "undefined" && navigator.onLine === false) {
          updateSyncIndicator("pending", "Offline — menunggu koneksi");
          return;
        }
        const attempt = typeof retries === "number" ? retries : 2;
        syncing = true;
        updateSyncIndicator("syncing", "Menyinkronisasi…");
        try {
          const remote = await apiRequest("/sync.php", null, "GET");
          if (!remote.empty) {
            const merged = mergeData(state.base, state.data, remote);
            applyMerged(merged, remote.version, remote);
          }
          // Hitung perubahan SETELAH merge. Dengan base = snapshot server
          // terbaru, hanya field yang benar-benar masih berbeda yang dikirim,
          // sehingga perubahan perangkat lain tidak tertimpa nilai lama.
          const pendingChanges = computeChanges();
          if (pendingChanges.length > 0) {
            await pushData(remote.empty ? 0 : remote.version, pendingChanges);
          }
          updateSyncIndicator("ok", "Tersinkron " + new Date().toLocaleTimeString("id-ID"));
        } catch (e) {
          if (
            (e.code === "VERSION_CONFLICT" || (e.status && e.status >= 500)) &&
            attempt > 0
          ) {
            syncing = false;
            await syncNow(attempt - 1);
            return;
          }
          if (e.code === "UNAUTHORIZED") {
            updateSyncIndicator("error", "Sesi perlu diperbarui. Silakan masuk lagi.");
            openAuthModal("Sesi perlu diperbarui. Silakan masuk lagi.");
          }
          if (
            e.code === "INVALID_RESPONSE" &&
            !state.authBusy &&
            !browserWindow.sessionStorage.getItem("taniku_reloaded")
          ) {
            browserWindow.sessionStorage.setItem("taniku_reloaded", "1");
            locationObj.reload();
            return;
          }
          updateSyncIndicator("error", e.message || "Sinkronisasi gagal");
        } finally {
          syncing = false;
        }
      }

      async function activateAccount(token, email, userId, refreshToken) {
        state.auth = {
          token: token,
          email: email,
          userId: userId,
          refreshToken: refreshToken || "",
        };
        kvSet(AUTH_KEY, JSON.stringify(state.auth));
        nativeSave(AUTH_KEY, JSON.stringify(state.auth));
        setAccountKeys(userId);
        ensureAccountDataFromLegacy(userId);
        renderAccountAvatar();
        const loaded = loadData();
        state.data = loaded;
        state.meta = loadMeta(loaded);
        state.savedData = clone(loaded);
        state.base = loadBase();
        state.selectedMusimId = null;
        renderCurrentPage();
        updateSyncIndicator("syncing", "Menyinkronisasi…");
        await syncNow();
        saveOfflineSnapshot();
      }

      async function submitAuth(event) {
        if (event) event.preventDefault();
        const emailEl = document.getElementById("authEmail");
        const passwordEl = document.getElementById("authPassword");
        const confirmEl = document.getElementById("authPasswordConfirm");
        const nameEl = document.getElementById("authName");
        if (!emailEl || !passwordEl) return;
        const email = emailEl.value.trim();
        const password = passwordEl.value;
        const action = state.authMode;
        if (action === "register" && (!confirmEl || password !== confirmEl.value)) {
          showToast("Konfirmasi kata sandi tidak sama", "error");
          if (confirmEl) confirmEl.focus();
          return;
        }
        const submit = document.getElementById("authSubmit");
        if (submit) {
          submit.disabled = true;
          submit.textContent = "Memproses…";
        }
        try {
          const response = await apiRequest("/auth.php", {
            action: action,
            email: email,
            password: password,
            name: action === "register" && nameEl ? nameEl.value.trim() : undefined,
            password_confirmation:
              action === "register" && confirmEl ? confirmEl.value : undefined,
          }, "POST");
          closeModal();
          if (response.needsVerification) {
            openVerificationModal(response.email);
            showToast("Email verifikasi sudah dikirim", "success");
            return;
          }
          await activateAccount(
            response.token,
            response.email,
            response.userId,
            response.refreshToken,
          );
          showToast("Berhasil masuk", "success");
          maybeStartCoachTour();
        } catch (e) {
          if (e.code === "EMAIL_NOT_VERIFIED") {
            closeModal();
            openVerificationModal(email, e.message);
            return;
          }
          showToast(e.message || "Gagal terhubung ke server", "error");
          if (submit) {
            submit.disabled = false;
            submit.textContent = action === "login" ? "Masuk" : "Buat Akun";
          }
        }
      }

      function setAuthMode(mode) {
        state.authMode = mode === "register" ? "register" : "login";
        openAuthModal();
      }

      function openAuthModal(message) {
        state.authBusy = true;
        const register = state.authMode === "register";
        openModal(
          "Akun Taniku",
          `
    ${message ? `<div class="card-sub" style="margin-bottom:12px;color:var(--danger)">${escapeHtml(message)}</div>` : ""}
    <div class="card-sub" style="margin-bottom:14px;">
      Masuk agar data tersinkron otomatis antar perangkat. Aplikasi tetap bisa dipakai tanpa akun.
    </div>
    <div class="auth-tabs">
      <button type="button" class="auth-tab ${register ? "" : "active"}" data-action="set-auth-mode" data-arg="login">Masuk</button>
      <button type="button" class="auth-tab ${register ? "active" : ""}" data-action="set-auth-mode" data-arg="register">Daftar</button>
    </div>
    <form id="authForm" onsubmit="submitAuth(event)">
      <label class="auth-field">Email
        <input id="authEmail" type="email" autocomplete="email" required placeholder="nama@email.com" />
      </label>
      <label class="auth-field" style="${register ? "" : "display:none"}">Nama (opsional)
        <input id="authName" type="text" autocomplete="name" maxlength="80" placeholder="Nama kamu" />
      </label>
      <label class="auth-field">Kata sandi
        <input id="authPassword" type="password" autocomplete="${register ? "new-password" : "current-password"}" required minlength="8" placeholder="Minimal 8 karakter" />
      </label>
      <label class="auth-field" style="${register ? "" : "display:none"}">Konfirmasi kata sandi
        <input id="authPasswordConfirm" type="password" autocomplete="new-password" ${register ? "required" : ""} minlength="8" placeholder="Ulangi kata sandi" />
      </label>
      ${register ? "" : `<button type="button" class="link" style="font-size:13px;padding:2px 0;margin-bottom:6px;" data-action="call" data-fn="openForgotModal">Lupa kata sandi?</button>`}
      <button id="authSubmit" type="submit" class="btn btn-primary" style="width:100%;margin-top:6px;">
        ${register ? "Buat Akun" : "Masuk"}
      </button>
    </form>
    <button type="button" class="btn btn-soft" style="width:100%;margin-top:8px;display:flex;flex-direction:column;gap:2px;" data-action="call" data-fn="skipAuth">
      <span style="font-size:15px;font-weight:600;">Lanjutkan tanpa akun</span>
      <span style="font-size:11px;font-weight:400;opacity:0.75;">Data hanya tersimpan di perangkat ini</span>
    </button>
    <div class="auth-note">Data kamu hanya dapat diakses dengan akun ini.</div>`
        );
      }

      function skipAuth() {
        kvSet(AUTH_SKIP_KEY, "1");
        closeModal();
        maybeStartCoachTour();
      }

      function openForgotModal() {
        openModal(
          "Lupa Kata Sandi",
          `
    <div class="card-sub" style="margin-bottom:14px;">
      Masukkan email akun kamu. Kami akan mengirim tautan untuk mengganti kata sandi.
    </div>
    <form onsubmit="forgotPassword(event)">
      <label class="auth-field">Email
        <input id="forgotEmail" type="email" required autocomplete="email" placeholder="nama@email.com" />
      </label>
      <button type="submit" class="btn btn-primary" style="width:100%;margin-top:8px;">Kirim Tautan Reset</button>
    </form>
    <button type="button" class="btn btn-soft" style="width:100%;margin-top:8px;" data-action="set-auth-mode" data-arg="login">Kembali ke Masuk</button>`
        );
      }

      async function forgotPassword(event) {
        if (event) event.preventDefault();
        const input = document.getElementById("forgotEmail");
        if (!input) return;
        try {
          const response = await apiRequest("/auth.php", {
            action: "forgot",
            email: input.value.trim(),
          }, "POST");
          showToast(response.message || "Tautan reset dikirim", "success");
          closeModal();
        } catch (e) {
          showToast(e.message || "Gagal mengirim tautan", "error");
        }
      }

      function openResetModal(token) {
        browserWindow.__tanikuResetToken = token;
        openModal(
          "Ganti Kata Sandi",
          `
    <div class="card-sub" style="margin-bottom:14px;">Masukkan kata sandi baru kamu.</div>
    <form onsubmit="submitReset(event)">
      <label class="auth-field">Kata sandi baru
        <input id="resetPassword" type="password" required minlength="8" autocomplete="new-password" placeholder="Minimal 8 karakter" />
      </label>
      <label class="auth-field">Konfirmasi kata sandi
        <input id="resetConfirm" type="password" required minlength="8" autocomplete="new-password" placeholder="Ulangi kata sandi" />
      </label>
      <button type="submit" class="btn btn-primary" style="width:100%;margin-top:8px;">Simpan Kata Sandi</button>
    </form>`
        );
      }

      async function submitReset(event) {
        if (event) event.preventDefault();
        const password = document.getElementById("resetPassword");
        const confirm = document.getElementById("resetConfirm");
        if (!password || !confirm) return;
        if (password.value !== confirm.value) {
          showToast("Konfirmasi kata sandi tidak sama", "error");
          return;
        }
        try {
          const response = await apiRequest("/auth.php", {
            action: "reset",
            token: browserWindow.__tanikuResetToken,
            password: password.value,
            password_confirmation: confirm.value,
          }, "POST");
          closeModal();
          browserWindow.__tanikuResetToken = null;
          historyObj.replaceState(
            null,
            "",
            locationObj.pathname.replace(/\/reset\/?$/, "/"),
          );
          showToast(response.message || "Kata sandi diganti", "success");
          state.authMode = "login";
          openAuthModal();
        } catch (e) {
          showToast(e.message || "Gagal mengganti kata sandi", "error");
        }
      }

      function resetTokenFromLocation() {
        const params = new URLSearchParams(locationObj.search);
        const direct = params.get("reset");
        if (direct) return direct;
        if (/\/reset\/?$/.test(locationObj.pathname)) return params.get("token");
        return null;
      }

      async function handleResetParam() {
        const token = resetTokenFromLocation();
        if (!token) return;
        openResetModal(token);
      }

      function openVerificationModal(email, message) {
        browserWindow.__tanikuVerifyEmail = email;
        openModal(
          "Verifikasi Email",
          `
    <div class="card-sub" style="margin-bottom:12px;">
      Tautan verifikasi sudah dikirim ke <b>${escapeHtml(email)}</b>.
      Buka email tersebut dan klik tombol <b>Verifikasi Email</b>.
      Cek juga folder Spam/Promosi kalau tidak muncul.
    </div>
    ${message ? `<div class="card-sub" style="margin-bottom:12px;color:var(--warning)">${escapeHtml(message)}</div>` : ""}
    <div style="display:flex; gap:8px;">
      <button type="button" class="btn btn-outline" style="flex:1;" data-action="call" data-fn="resendVerification">Kirim Ulang</button>
      <button type="button" class="btn btn-primary" style="flex:1;" data-action="call" data-fn="afterVerify">Sudah Verifikasi</button>
    </div>
    <button type="button" class="btn btn-soft" style="width:100%;margin-top:8px;" data-action="call" data-fn="closeModal">Nanti saja</button>
    <div class="auth-note">Akun baru aktif setelah email diverifikasi.</div>`
        );
      }

      async function resendVerification() {
        const email = browserWindow.__tanikuVerifyEmail;
        if (!email) return;
        try {
          const response = await apiRequest("/auth.php", {
            action: "resend",
            email: email,
          }, "POST");
          showToast(response.message || "Email verifikasi dikirim ulang", "success");
        } catch (e) {
          showToast(e.message || "Gagal mengirim ulang", "error");
        }
      }

      function afterVerify() {
        closeModal();
        state.authMode = "login";
        openAuthModal("Silakan masuk kembali setelah email terverifikasi.");
      }

      async function handleVerifyParam() {
        const token = new URLSearchParams(locationObj.search).get("verify");
        if (!token) return;
        try {
          const response = await apiRequest("/auth.php", {
            action: "verify",
            token: token,
          }, "POST");
          showToast(
            response.alreadyVerified
              ? "Email sudah terverifikasi"
              : "Email berhasil diverifikasi. Silakan masuk.",
            "success"
          );
          historyObj.replaceState(null, "", locationObj.pathname);
        } catch (e) {
          showToast(e.message || "Verifikasi gagal", "error");
        }
        state.authMode = "login";
        openAuthModal();
      }

      function openWelcomeModal() {
        openModal(
          "Selamat datang di Taniku",
          `
    <div class="card-sub" style="margin-bottom:14px;">
      Catat lahan, aktivitas, biaya, dan panen seperti biasa. Masuk dengan akun agar
      data tersinkron otomatis dan bisa dibuka dari perangkat lain.
    </div>
    <div style="display:flex; gap:8px;">
      <button type="button" class="btn btn-primary" style="flex:1;" data-action="set-auth-mode" data-arg="login">Masuk / Daftar</button>
      <button type="button" class="btn btn-outline" style="flex:1;" data-action="call" data-fn="skipAuth">Lanjutkan tanpa akun</button>
    </div>`
        );
      }

      function openAccountModal() {
        if (!state.auth) {
          openAuthModal();
          return;
        }
        const status = state.syncMessage || "Belum disinkronisasi";
        openModal(
          "Akun & Sinkronisasi",
          `
    <div class="card-sub" style="margin-bottom:10px;">
      Masuk sebagai <b>${escapeHtml(state.auth.email)}</b>
    </div>
    <div class="card" style="padding:12px;margin-bottom:14px;">
      <div style="font-size:13px;color:var(--text-muted);">Status sinkronisasi</div>
      <div id="syncStatusText" style="font-weight:600;">${escapeHtml(status)}</div>
      <button type="button" class="btn btn-primary btn-block" style="margin-top:8px;" data-action="call" data-fn="syncNow">Sinkron sekarang</button>
    </div>
    <div style="display:flex; gap:8px;">
      <button type="button" class="btn btn-outline" style="flex:1;" data-action="call" data-fn="openAccountSettings">Pengaturan</button>
      <button type="button" class="btn btn-outline" style="flex:1;" data-action="call" data-fn="logoutAccount">Keluar</button>
    </div>`
        );
      }

      function clearLocalSession(options) {
        const opts = options || {};
        const userId = state.auth && state.auth.userId;
        state.auth = null;
        kvRemove(AUTH_KEY);
        kvRemove(LAST_USER_KEY);
        kvRemove(AUTH_SKIP_KEY);
        renderAccountAvatar();
        if (opts.wipe && userId) {
          // Akun dihapus: hapus salinan lokal milik akun tersebut.
          kvRemove("taniku_v1_" + userId);
          kvRemove("taniku_meta_v1_" + userId);
          kvRemove("taniku_sync_base_v1_" + userId);
        }
        // Kembali ke key "tamu" agar data akun lama tidak termuat lagi.
        setAccountKeys();
        state.data = emptyData();
        state.meta = {};
        state.savedData = clone(state.data);
        state.base = { version: 0, data: emptyData(), meta: {} };
        state.selectedMusimId = null;
        state.search = { lahan: "", aktivitas: "", panen: "" };
        state.filterLahan = { aktivitas: null, panen: null };
        state.dateFilter = {
          aktivitas: { from: "", to: "" },
          panen: { from: "", to: "" },
        };
        kvRemove(OFFLINE_SNAPSHOT_KEY);
        kvRemove(DATA_SAVED_AT_KEY);
        closeModal();
        navigate("home", true);
        updateSyncIndicator("pending", "Data akun disembunyikan");
      }

      async function logoutAccount() {
        try {
          await apiRequest("/auth.php", { action: "logout" }, "POST");
        } catch (e) {}
        clearLocalSession({ wipe: false });
        showToast(
          "Telah keluar. Data akun disembunyikan dari perangkat ini.",
          "success",
        );
      }

      function openAccountSettings() {
        openModal(
          "Pengaturan Akun",
          `
    <div class="form-section-title">Ganti kata sandi</div>
    <form onsubmit="submitChangePassword(event)" style="margin-bottom:18px;">
      <label class="auth-field">Kata sandi lama
        <input type="password" name="current_password" required autocomplete="current-password" />
      </label>
      <label class="auth-field">Kata sandi baru
        <input type="password" name="new_password" required minlength="8" autocomplete="new-password" />
      </label>
      <label class="auth-field">Konfirmasi kata sandi baru
        <input type="password" name="new_password_confirmation" required minlength="8" autocomplete="new-password" />
      </label>
      <button type="submit" class="btn btn-primary" style="width:100%;">Simpan Kata Sandi</button>
    </form>

    <div class="form-section-title">Ganti email</div>
    <form onsubmit="submitChangeEmail(event)" style="margin-bottom:18px;">
      <label class="auth-field">Email baru
        <input type="email" name="new_email" required autocomplete="email" placeholder="nama@email.com" />
      </label>
      <label class="auth-field">Kata sandi saat ini
        <input type="password" name="password" required autocomplete="current-password" />
      </label>
      <button type="submit" class="btn btn-outline" style="width:100%;">Kirim Verifikasi</button>
    </form>

    <div class="form-section-title">Sesi &amp; akun</div>
    <!-- Kirim ulang semua data dihapus -->
    <button type="button" class="btn btn-soft" style="width:100%;margin-bottom:8px;" data-action="call" data-fn="logoutAllDevices">Keluar dari semua perangkat</button>
    <button type="button" class="btn btn-outline" style="width:100%;color:var(--danger);border-color:var(--danger);" data-action="call" data-fn="openDeleteAccount">Hapus akun</button>`
        );
      }

      async function submitChangePassword(event) {
        if (event) event.preventDefault();
        const fd = new FormData(event.target);
        try {
          const response = await apiRequest("/auth.php", {
            action: "change_password",
            current_password: fd.get("current_password"),
            new_password: fd.get("new_password"),
            new_password_confirmation: fd.get("new_password_confirmation"),
          }, "POST");
          event.target.reset();
          showToast(response.message || "Kata sandi diperbarui", "success");
        } catch (e) {
          showToast(e.message || "Gagal memperbarui kata sandi", "error");
        }
      }

      async function submitChangeEmail(event) {
        if (event) event.preventDefault();
        const fd = new FormData(event.target);
        try {
          const response = await apiRequest("/auth.php", {
            action: "change_email",
            new_email: String(fd.get("new_email") || "").trim(),
            password: fd.get("password"),
          }, "POST");
          const email = response.email;
          if (state.auth && email) {
            state.auth.email = email;
            kvSet(AUTH_KEY, JSON.stringify(state.auth));
          }
          openVerificationModal(email, "Email berubah. Verifikasi email baru kamu.");
          showToast(response.message || "Email diperbarui", "success");
        } catch (e) {
          showToast(e.message || "Gagal mengubah email", "error");
        }
      }

      async function logoutAllDevices() {
        try {
          const response = await apiRequest("/auth.php", { action: "logout_all" }, "POST");
          clearLocalSession({ wipe: false });
          showToast(response.message || "Semua perangkat dikeluarkan", "success");
        } catch (e) {
          showToast(e.message || "Gagal", "error");
        }
      }

      function openDeleteAccount() {
        openModal(
          "Hapus Akun",
          `
    <div class="card-sub" style="margin-bottom:14px;color:var(--danger);">
      Akun beserta seluruh data di server akan dihapus permanen. Salinan data akun ini di perangkat juga dibersihkan. Tindakan ini tidak bisa dibatalkan.
    </div>
    <form onsubmit="submitDeleteAccount(event)">
      <label class="auth-field">Kata sandi
        <input type="password" name="password" required autocomplete="current-password" />
      </label>
      <label class="auth-field">Ketik <b>hapus akun</b> untuk konfirmasi
        <input type="text" name="confirm" required placeholder="hapus akun" />
      </label>
      <button type="submit" class="btn btn-danger" style="width:100%;">Hapus Akun Saya</button>
    </form>
    <button type="button" class="btn btn-soft" style="width:100%;margin-top:8px;" data-action="call" data-fn="openAccountSettings">Batal</button>`
        );
      }

      async function submitDeleteAccount(event) {
        if (event) event.preventDefault();
        const fd = new FormData(event.target);
        try {
          const response = await apiRequest("/auth.php", {
            action: "delete_account",
            password: fd.get("password"),
            confirm: fd.get("confirm"),
          }, "POST");
          clearLocalSession({ wipe: true });
          showToast(response.message || "Akun dihapus", "success");
          locationObj.reload();
        } catch (e) {
          showToast(e.message || "Gagal menghapus akun", "error");
        }
      }


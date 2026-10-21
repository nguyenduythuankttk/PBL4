/* Live ESP32 camera; AI, authentication and restaurant results remain demonstrations. */
(() => {
  'use strict';

  const config = window.FOOD_DEMO_CONFIG || {};
  const samples = config.samples || [{ id: 'foodlens-eel', dish: 'Cơm lươn', label: 'Cơm lươn · ảnh mẫu FoodLens', image: 'assets/foodlens-sample.png', resultImage: 'assets/foodlens-sample.png', confidence: 0.92 }];
  const location = config.location || { label: 'Vị trí minh họa', lat: 10.7756, lng: 106.7004 };
  const sample = samples[0];
  const camera = config.camera || {};
  const $ = (id) => document.getElementById(id);
  const storageKey = 'food-discovery-demo-history-v1';
  const state = {
    source: 'upload', input: null, result: null, busy: false, inputLoading: false, selectionVersion: 0,
    cameraConnected: false, cameraConnecting: false, streamRunning: false, autoCapture: false,
    cameraVersion: 0, cameraTimer: null, cameraError: '',
    nextCaptureAt: 0, captureCount: 0, cameraSession: null,
    user: null, pendingAction: null, history: [], historyReady: true,
    toastTimer: null, currentSample: sample,
  };

  const formatTime = (time) => new Date(time).toLocaleString('vi-VN', { hour: '2-digit', minute: '2-digit', day: '2-digit', month: '2-digit', year: 'numeric' });
  const wait = (ms) => new Promise((resolve) => setTimeout(resolve, ms));
  const uid = () => (typeof crypto.randomUUID === 'function' ? crypto.randomUUID() : `${Date.now()}-${Math.random().toString(36).slice(2)}`);
  const userKey = (name) => name.normalize('NFKC').trim().toLocaleLowerCase('vi-VN');

  function setText(id, text) { if ($(id)) $(id).textContent = text; }
  function setButtonText(id, text) {
    const element = $(id);
    if (!element) return;
    for (const child of [...element.childNodes]) if (child.nodeType === Node.TEXT_NODE) child.remove();
    element.append(document.createTextNode(text));
  }
  function show(id, visible) { if ($(id)) $(id).hidden = !visible; }
  function notify(message) {
    const node = $('toast');
    if (!node) return;
    node.textContent = message;
    node.classList.add('show');
    clearTimeout(state.toastTimer);
    state.toastTimer = setTimeout(() => node.classList.remove('show'), 4200);
  }
  function openDialog(id) {
    const dialog = $(id);
    if (!dialog || dialog.open) return;
    dialog.showModal();
  }
  function closeDialog(id) { if ($(id)?.open) $(id).close(); }
  function node(tag, className, text) {
    const el = document.createElement(tag);
    if (className) el.className = className;
    if (text !== undefined) el.textContent = text;
    return el;
  }
  function button(text, action, className = 'button button-secondary') {
    const el = node('button', className, text);
    el.type = 'button';
    el.addEventListener('click', action);
    return el;
  }

  function readHistory() {
    try {
      const saved = JSON.parse(localStorage.getItem(storageKey) || '[]');
      if (!Array.isArray(saved)) throw new Error('Invalid history');
      state.history = saved
        .filter((entry) => entry && typeof entry.id === 'string' && typeof entry.owner === 'string' && typeof entry.imageUrl === 'string' && typeof entry.dish === 'string' && Number.isFinite(entry.capturedAt))
        .map((entry) => {
          // Keep saved sample entries readable after replacing bundled images.
          const previousImages = ['assets/food-sample.jpg', 'assets/result.jpg'];
          const usesPreviousImage = previousImages.includes(entry.imageUrl);
          return {
            ...entry,
            imageUrl: usesPreviousImage ? sample.image : entry.imageUrl,
            resultImage: previousImages.includes(entry.resultImage) ? (sample.resultImage || sample.image) : entry.resultImage,
            label: usesPreviousImage && entry.isSample ? sample.label : entry.label,
          };
        });
      state.historyReady = true;
    } catch {
      state.history = [];
      state.historyReady = false;
    }
  }

  function useSample(announce = true) {
    if (state.busy) return;
    state.selectionVersion += 1;
    state.inputLoading = false;
    state.input = { imageUrl: sample.image, resultImage: sample.resultImage, dish: sample.dish, confidence: sample.confidence, label: sample.label, isSample: true };
    state.result = null;
    setText('result-status', 'Sẵn sàng');
    renderResult();
    $('upload-preview').src = sample.image;
    $('upload-preview').alt = sample.label;
    show('upload-preview', true);
    show('upload-empty', false);
    setText('upload-name', 'Ảnh món ăn mẫu');
    setText('upload-meta', 'Ảnh mẫu có sẵn · thử toàn bộ luồng nhận diện');
    setText('file-error', '');
    show('file-error', false);
    if ($('file-input')) $('file-input').value = '';
    updateControls();
    if (announce) notify('Đã chọn ảnh mẫu. Bấm “Nhận diện thử” để chạy mô phỏng.');
  }

  async function fileAsPreview(file) {
    const allowedTypes = ['image/jpeg', 'image/png', 'image/gif', 'image/webp'];
    const allowedFile = file.type ? allowedTypes.includes(file.type.toLowerCase()) : /\.(jpe?g|png|webp|gif)$/i.test(file.name);
    if (!allowedFile) throw new Error('Vui lòng chọn một tệp ảnh JPG, PNG, GIF hoặc WebP.');
    if (file.size > 8 * 1024 * 1024) throw new Error('Ảnh quá lớn. Vui lòng chọn ảnh tối đa 8 MB.');
    const objectUrl = URL.createObjectURL(file);
    try {
      const img = new Image();
      await new Promise((resolve, reject) => {
        img.onload = resolve;
        img.onerror = () => reject(new Error('Trình duyệt chưa đọc được ảnh này. Hãy thử JPG, PNG hoặc WebP.'));
        img.src = objectUrl;
      });
      if (!img.naturalWidth || !img.naturalHeight) throw new Error('Ảnh không hợp lệ.');
      const scale = Math.min(1, 1000 / Math.max(img.naturalWidth, img.naturalHeight));
      const canvas = document.createElement('canvas');
      canvas.width = Math.max(1, Math.round(img.naturalWidth * scale));
      canvas.height = Math.max(1, Math.round(img.naturalHeight * scale));
      const context = canvas.getContext('2d');
      if (!context) throw new Error('Trình duyệt chưa hỗ trợ xem trước ảnh.');
      context.fillStyle = '#fff';
      context.fillRect(0, 0, canvas.width, canvas.height);
      context.drawImage(img, 0, 0, canvas.width, canvas.height);
      return { imageUrl: canvas.toDataURL('image/jpeg', 0.8), width: img.naturalWidth, height: img.naturalHeight };
    } finally { URL.revokeObjectURL(objectUrl); }
  }

  async function selectFile(file) {
    if (!file || state.busy) return;
    const selectionVersion = ++state.selectionVersion;
    state.inputLoading = true;
    setText('file-error', '');
    show('file-error', false);
    updateControls();
    try {
      const preview = await fileAsPreview(file);
      if (selectionVersion !== state.selectionVersion) return;
      state.input = { imageUrl: preview.imageUrl, resultImage: preview.imageUrl, dish: sample.dish, confidence: sample.confidence, label: file.name, isSample: false };
      state.result = null;
      setText('result-status', 'Sẵn sàng');
      renderResult();
      $('upload-preview').src = preview.imageUrl;
      $('upload-preview').alt = `Ảnh bạn chọn: ${file.name}`;
      show('upload-preview', true);
      show('upload-empty', false);
      setText('upload-name', file.name);
      setText('upload-meta', `${preview.width} × ${preview.height} px · ${(file.size / 1024 / 1024).toFixed(2)} MB · chỉ xem trên thiết bị`);
      show('file-error', false);
      notify('Ảnh đã sẵn sàng. Kết quả nhận diện sẽ được mô phỏng, ảnh không được gửi đi.');
    } catch (error) {
      if (selectionVersion !== state.selectionVersion) return;
      setText('file-error', error.message);
      show('file-error', true);
      notify(error.message);
    } finally {
      if (selectionVersion === state.selectionVersion) {
        state.inputLoading = false;
        updateControls();
      }
    }
  }

  function switchSource(source) {
    if (state.busy) return;
    if (source !== 'camera') disconnectCamera();
    state.source = source;
    show('upload-panel', source === 'upload');
    show('camera-panel', source === 'camera');
    for (const kind of ['upload', 'camera']) {
      $('source-' + kind)?.classList.toggle('active', source === kind);
      $('source-' + kind)?.setAttribute('aria-pressed', String(source === kind));
    }
    updateControls();
    tickCamera();
  }

  function intervalSeconds() {
    const value = Number($('capture-interval')?.value || 5);
    return Math.max(3, Math.min(30, Number.isFinite(value) ? value : 5));
  }
  function stopAuto() {
    state.autoCapture = false;
    state.nextCaptureAt = 0;
  }
  function cameraMessage(message = '') {
    state.cameraError = message;
    setText('camera-error', message);
    show('camera-error', !!message);
  }
  function releaseStream() {
    state.cameraVersion += 1;
    clearInterval(state.cameraTimer);
    state.cameraTimer = null;
    const img = $('camera-image');
    if (img) {
      img.onload = null;
      img.onerror = null;
      img.removeAttribute('src');
      img.hidden = true;
    }
  }
  function disconnectCamera() {
    stopAuto();
    releaseStream();
    state.cameraConnected = false;
    state.cameraConnecting = false;
    state.streamRunning = false;
    cameraMessage();
    setText('camera-placeholder', 'Nhấn “Kết nối ESP32” để xem camera.');
    show('camera-placeholder', true);
    updateControls();
    tickCamera();
  }
  function startCameraStream() {
    releaseStream();
    cameraMessage();
    state.cameraConnecting = true;
    state.streamRunning = false;
    const version = state.cameraVersion;
    // A fresh element prevents late load/error events from an old connection.
    const img = document.createElement('img');
    img.id = 'camera-image';
    img.alt = 'Hình ảnh trực tiếp từ ESP32';
    img.crossOrigin = 'anonymous';
    img.hidden = true;
    $('camera-image').replaceWith(img);
    setText('camera-placeholder', 'Đang kết nối ESP32…');
    show('camera-placeholder', true);
    const failed = () => {
      if (version !== state.cameraVersion) return;
      disconnectCamera();
      cameraMessage('Không tải được stream ESP32. Kiểm tra nguồn camera, kết nối cùng mạng và thử đóng stream ở tab khác rồi kết nối lại.');
      setText('camera-placeholder', 'Chưa nhận được hình từ ESP32.');
      tickCamera();
    };
    const ready = () => {
      if (version !== state.cameraVersion || !img.naturalWidth || !img.naturalHeight) return;
      clearInterval(state.cameraTimer);
      state.cameraTimer = null;
      state.cameraConnecting = false;
      state.cameraConnected = true;
      state.streamRunning = true;
      img.hidden = false;
      show('camera-placeholder', false);
      updateControls();
      tickCamera();
    };
    img.onload = ready;
    img.onerror = failed;
    const started = Date.now();
    // MJPEG can show its first frame before the continuous response fires load.
    state.cameraTimer = setInterval(() => {
      if (img.naturalWidth && img.naturalHeight) ready();
      else if (Date.now() - started > 12000) failed();
    }, 200);
    if (camera.streamUrl) img.src = camera.streamUrl;
    else failed();
    updateControls();
    tickCamera();
  }
  function connectCamera() {
    if (state.busy) return;
    if (state.cameraConnected || state.cameraConnecting) {
      disconnectCamera();
      return;
    }
    state.cameraSession = { id: uid(), startedAt: Date.now() };
    state.captureCount = 0;
    startCameraStream();
  }
  function cameraSnapshot() {
    const img = $('camera-image');
    if (!img?.naturalWidth || !img.naturalHeight) throw new Error('Chưa có khung hình từ ESP32. Hãy kết nối lại camera.');
    const scale = Math.min(1, 1000 / Math.max(img.naturalWidth, img.naturalHeight));
    const canvas = document.createElement('canvas');
    canvas.width = Math.max(1, Math.round(img.naturalWidth * scale));
    canvas.height = Math.max(1, Math.round(img.naturalHeight * scale));
    const context = canvas.getContext('2d');
    if (!context) throw new Error('Trình duyệt chưa hỗ trợ chụp ảnh camera.');
    context.drawImage(img, 0, 0, canvas.width, canvas.height);
    return canvas.toDataURL('image/jpeg', 0.8);
  }
  function toggleCamera() {
    if (!state.cameraConnected || state.cameraConnecting || state.busy) return;
    if (!state.streamRunning) {
      startCameraStream();
      return;
    }
    let frozenImage = null;
    try { frozenImage = cameraSnapshot(); } catch { /* Pausing still stops the connection. */ }
    stopAuto();
    releaseStream();
    state.streamRunning = false;
    if (frozenImage) {
      $('camera-image').src = frozenImage;
      show('camera-image', true);
    }
    setText('camera-placeholder', 'Đã tạm dừng camera. Nhấn “Tiếp tục” để xem.');
    show('camera-placeholder', !frozenImage);
    updateControls();
    tickCamera();
  }
  function toggleAuto() {
    if (!state.cameraConnected || !state.streamRunning) return;
    state.autoCapture = !state.autoCapture;
    state.nextCaptureAt = state.autoCapture ? Date.now() + intervalSeconds() * 1000 : 0;
    updateControls();
    tickCamera();
    notify(state.autoCapture ? `Đã bật chụp tự động mỗi ${intervalSeconds()} giây. Lượt chụp sẽ được bỏ qua nếu AI đang xử lý.` : 'Đã dừng chụp tự động.');
  }
  function tickCamera() {
    setText('camera-count', `${state.captureCount} ảnh đã chụp`);
    setText('camera-status', state.cameraConnecting ? 'Đang kết nối ESP32…' : !state.cameraConnected ? (state.cameraError ? 'Không kết nối được ESP32' : 'Chưa kết nối ESP32') : state.streamRunning ? 'Đang xem trực tiếp · ESP32' : 'Đã tạm dừng stream');
    if (state.cameraConnected && state.streamRunning) {
      setText('camera-timestamp', new Date().toLocaleTimeString('vi-VN'));
    } else if (!state.cameraConnected) setText('camera-timestamp', '--:--:--');
    if (!state.autoCapture) {
      setText('capture-next', 'Chụp thủ công hoặc bật chế độ tự động');
      return;
    }
    const remaining = Math.max(0, Math.ceil((state.nextCaptureAt - Date.now()) / 1000));
    setText('capture-next', state.busy ? 'Đang xử lý ảnh · không tạo hàng đợi' : `Lượt chụp tiếp theo sau ${remaining} giây`);
    if (Date.now() >= state.nextCaptureAt) {
      state.nextCaptureAt = Date.now() + intervalSeconds() * 1000;
      if (!state.busy && state.streamRunning) captureCamera(true);
    }
  }

  function updateControls() {
    if ($('detect-btn')) $('detect-btn').disabled = state.busy || state.inputLoading || !state.input;
    for (const id of ['source-upload', 'source-camera']) if ($(id)) $(id).disabled = state.busy;
    for (const id of ['history-open', 'login-open']) if ($(id)) $(id).disabled = state.busy;
    if ($('file-input')) $('file-input').disabled = state.busy;
    if ($('sample-select')) $('sample-select').disabled = state.busy;
    if ($('save-result')) $('save-result').disabled = state.busy || !state.result;
    if ($('camera-connect')) {
      $('camera-connect').disabled = state.busy;
      $('camera-connect').textContent = state.cameraConnecting ? 'Hủy kết nối' : state.cameraConnected ? 'Ngắt kết nối' : 'Kết nối ESP32';
    }
    if ($('camera-toggle')) {
      $('camera-toggle').disabled = !state.cameraConnected || state.cameraConnecting || state.busy;
      $('camera-toggle').textContent = state.streamRunning ? 'Tạm dừng' : 'Tiếp tục';
    }
    if ($('camera-capture')) $('camera-capture').disabled = !state.cameraConnected || !state.streamRunning || state.busy;
    if ($('camera-auto')) {
      $('camera-auto').disabled = !state.cameraConnected || !state.streamRunning;
      $('camera-auto').textContent = state.autoCapture ? 'Dừng tự động' : 'Chụp tự động';
      $('camera-auto').classList.toggle('active', state.autoCapture);
    }
    if ($('camera-image')) $('camera-image').classList.toggle('streaming', state.cameraConnected && state.streamRunning);
    $('camera-live-dot')?.classList.toggle('live', state.streamRunning);
    if ($('camera-frame')) {
      $('camera-frame').classList.toggle('connected', state.cameraConnected);
      $('camera-frame').classList.toggle('streaming', state.cameraConnected && state.streamRunning);
    }
    setButtonText('detect-btn', state.busy ? 'Đang nhận diện…' : 'Nhận diện thử');
  }

  async function runDetection(input, source, automatic = false) {
    if (state.busy || (source === 'upload' && state.inputLoading) || !input) return;
    const snapshot = {
      id: uid(), imageUrl: input.imageUrl, resultImage: input.resultImage || input.imageUrl,
      dish: input.dish || sample.dish, confidence: input.confidence ?? sample.confidence,
      label: input.label, isSample: !!input.isSample, source, capturedAt: Date.now(),
      session: source === 'camera' ? { ...state.cameraSession } : null, corrected: false,
    };
    state.busy = true;
    show('progress-panel', true);
    show('result-empty', false);
    show('result-content', false);
    setText('result-status', 'Đang chạy mô phỏng');
    updateControls();
    const phases = [
      ['Đang chuẩn bị ảnh trên thiết bị…', 18, 320],
      ['Đang mô phỏng AI nhận diện món ăn…', 62, 600],
      ['Đang tạo danh sách quán minh họa…', 92, 480],
    ];
    try {
      for (const [message, percent, delay] of phases) {
        setText('progress-label', message);
        if ($('progress-bar')) { $('progress-bar').style.width = `${percent}%`; $('progress-bar').setAttribute('aria-valuenow', String(percent)); }
        await wait(delay);
      }
      state.result = snapshot;
      renderResult();
      if (!automatic) notify('Đã nhận diện mô phỏng một món ăn. Bạn có thể xem quán gợi ý cho món này, không cần đăng nhập.');
    } finally {
      state.busy = false;
      show('progress-panel', false);
      updateControls();
    }
  }

  function captureCamera(automatic = false) {
    if (!state.cameraConnected || !state.streamRunning || state.busy) return;
    try {
      const imageUrl = cameraSnapshot();
      cameraMessage();
      state.captureCount += 1;
      runDetection({ imageUrl, resultImage: imageUrl, label: `Ảnh ESP32 #${state.captureCount}`, isSample: false }, 'camera', automatic);
      tickCamera();
    } catch (error) {
      stopAuto();
      cameraMessage(error.name === 'SecurityError' ? 'Camera chưa cho phép chụp ảnh từ trang này (CORS). Cần bật quyền truy cập ảnh trên ESP32.' : error.message);
      updateControls();
      tickCamera();
    }
  }

  function renderResult() {
    const result = state.result;
    show('result-empty', !result);
    show('result-content', !!result);
    if (!result) { renderRestaurants(); return; }
    if ($('result-image')) { $('result-image').src = result.resultImage || result.imageUrl; $('result-image').alt = `Kết quả mô phỏng: ${result.dish}`; }
    setText('dish-name', result.dish);
    setText('confidence', result.corrected ? 'Đã chọn' : `${Math.round(result.confidence * 100)}%`);
    setText('result-time', formatTime(result.capturedAt));
    setText('result-source', result.source === 'camera' ? (result.isSample ? 'Ảnh ESP32 mô phỏng cũ' : 'Ảnh chụp ESP32') : result.isSample ? 'Ảnh mẫu FoodLens' : 'Ảnh từ thiết bị');
    setText('result-status', result.corrected ? 'Đã chỉnh · mô phỏng' : 'Kết quả mô phỏng');
    renderRestaurants();
    updateControls();
  }

  const restaurantProfiles = {
    'Cơm lươn': [{ name: 'Unagi House', type: 'Cơm lươn Nhật Bản', icon: '🍱' }, { name: 'Bếp Nhật Mộc', type: 'Món Nhật & cơm lươn', icon: '🍚' }, { name: 'Unagi Corner', type: 'Cơm lươn & sushi', icon: '🍱' }, { name: 'Tori Kitchen', type: 'Ẩm thực Nhật', icon: '🥢' }, { name: 'Bếp Lươn 88', type: 'Các món từ lươn', icon: '🍲' }, { name: 'Nhật Quán Sora', type: 'Món Nhật gia đình', icon: '🍱' }],
    'Đậu phụ': [{ name: 'Bếp Chay An', type: 'Món chay & đậu phụ', icon: '🥗' }, { name: 'Đậu Nhà Mình', type: 'Đậu phụ & cơm nhà', icon: '🍲' }, { name: 'An Nhiên Kitchen', type: 'Ẩm thực chay', icon: '🌿' }, { name: 'Bếp Lành', type: 'Đậu phụ & rau củ', icon: '🥬' }, { name: 'Chay Mộc', type: 'Cơm chay', icon: '🍚' }, { name: 'Green Bowl', type: 'Các món từ đậu', icon: '🥗' }],
    'Sushi': [{ name: 'Sushi Kumo', type: 'Sushi & sashimi', icon: '🍣' }, { name: 'Maki Kitchen', type: 'Sushi cuộn', icon: '🍣' }, { name: 'Sushi Mori', type: 'Ẩm thực Nhật', icon: '🥢' }, { name: 'Hana Sushi', type: 'Sushi & cơm Nhật', icon: '🍱' }, { name: 'Tokyo Roll', type: 'Sushi cuộn & sashimi', icon: '🍣' }, { name: 'Sushi Zen', type: 'Món Nhật gia đình', icon: '🍱' }],
    'Phở': [{ name: 'Phở Nhà Mộc', type: 'Phở bò & phở gà', icon: '🍜' }, { name: 'Phở Nắng', type: 'Phở bò truyền thống', icon: '🍜' }, { name: 'Phở Góc Phố', type: 'Phở bò & gà', icon: '🥢' }, { name: 'Phở Bếp Nhà', type: 'Phở gia đình', icon: '🍲' }, { name: 'Phở Ấm', type: 'Phở bò tái chín', icon: '🍜' }, { name: 'Phở Việt Mộc', type: 'Ẩm thực Việt', icon: '🍜' }],
    'Pizza': [{ name: 'Pizza Garden', type: 'Pizza nướng & pasta', icon: '🍕' }, { name: 'Bếp Pizza Mộc', type: 'Pizza lò nướng', icon: '🍕' }, { name: 'Slice & Smile', type: 'Pizza & salad', icon: '🍕' }, { name: 'Pizza Corner', type: 'Pizza gia đình', icon: '🍝' }, { name: 'Basil Pizza', type: 'Pizza & món Ý', icon: '🌿' }, { name: 'Pizza Nắng', type: 'Pizza & pasta', icon: '🍕' }],
  };
  const restaurantFacts = [
    { stars: 4.8, reviews: 128, distance: 0.8, address: 'Khu vực Đồng Khởi' },
    { stars: 4.6, reviews: 246, distance: 1.2, address: 'Khu vực Nguyễn Huệ' },
    { stars: 4.9, reviews: 76, distance: 2.4, address: 'Khu vực Lê Thánh Tôn' },
    { stars: 4.4, reviews: 183, distance: 2.8, address: 'Khu vực Bến Thành' },
    { stars: 4.7, reviews: 58, distance: 4.1, address: 'Khu vực Võ Thị Sáu' },
    { stars: 4.2, reviews: 92, distance: 4.8, address: 'Khu vực Tân Định' },
  ];

  function mapSearch(dish) {
    return `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(`${dish} gần ${location.lat},${location.lng}`)}`;
  }
  function renderRestaurants() {
    const container = $('restaurant-list');
    if (!container) return;
    container.replaceChildren();
    const dish = state.result?.dish;
    show('restaurant-empty', !dish);
    if (!dish) { setText('restaurant-summary', 'Nhận diện một ảnh để xem quán phù hợp'); return; }
    const radius = Number($('radius-filter')?.value || 3);
    const minStars = Number($('stars-filter')?.value || 4);
    const sorting = $('sort-filter')?.value || 'recommended';
    const profiles = restaurantProfiles[dish] || restaurantProfiles[sample.dish];
    const restaurants = profiles.map((profile, index) => ({ ...profile, ...restaurantFacts[index] })).filter((entry) => entry.distance <= radius && entry.stars >= minStars && entry.reviews >= 20);
    if (['distance', 'nearest', 'near'].includes(sorting)) restaurants.sort((a, b) => a.distance - b.distance);
    else if (['reviews', 'popular'].includes(sorting)) restaurants.sort((a, b) => b.reviews - a.reviews);
    else if (['rating', 'stars', 'highest'].includes(sorting)) restaurants.sort((a, b) => b.stars - a.stars || b.reviews - a.reviews);
    else restaurants.sort((a, b) => (b.stars - b.distance * 0.09 + Math.log10(b.reviews) * 0.1) - (a.stars - a.distance * 0.09 + Math.log10(a.reviews) * 0.1));
    setText('restaurant-summary', `${restaurants.length} quán minh họa phù hợp với ${dish} · trong ${radius} km`);
    setText('recommendations-status', 'Xem công khai · không cần đăng nhập');
    show('restaurant-empty', restaurants.length === 0);
    if (!restaurants.length) setText('restaurant-empty', 'Chưa có quán minh họa phù hợp. Thử tăng bán kính hoặc giảm điểm sao tối thiểu.');
    for (const [index, entry] of restaurants.entries()) {
      const card = node('article', 'restaurant-card');
      const top = node('div', 'restaurant-top');
      const photo = node('div', `restaurant-photo restaurant-photo-${index % 3}`, entry.icon);
      photo.setAttribute('aria-hidden', 'true');
      top.append(photo, node('span', 'restaurant-label', 'QUÁN MINH HỌA'));
      const body = node('div', 'restaurant-body');
      body.append(node('h3', 'restaurant-name', entry.name));
      body.append(node('div', 'restaurant-rating', `★ ${entry.stars.toFixed(1)}  ·  ${entry.reviews} đánh giá mẫu`));
      body.append(node('p', 'restaurant-meta', entry.type));
      body.append(node('p', 'restaurant-distance', `${entry.distance.toFixed(1)} km  ·  ${entry.address}`));
      const actions = node('div', 'restaurant-actions');
      const link = node('a', 'map-link', 'Tìm trên bản đồ ↗');
      link.href = mapSearch(dish);
      link.target = '_blank';
      link.rel = 'noopener noreferrer';
      link.setAttribute('aria-label', `Tìm ${dish} trên Google Maps quanh vị trí demo`);
      link.title = 'Tìm món quanh vị trí demo; không phải địa chỉ xác thực của quán minh họa';
      actions.append(link);
      body.append(actions);
      card.append(top, body);
      container.append(card);
    }
  }

  function updateAccount() {
    setText('user-label', state.user ? `${state.user.name} · Đăng xuất` : 'Đăng nhập demo');
    if ($('login-open')) {
      $('login-open').setAttribute('aria-label', state.user ? `Đăng xuất tài khoản demo ${state.user.name}` : 'Đăng nhập tài khoản demo để lưu lịch sử');
      $('login-open').title = state.user ? `Tài khoản demo: ${state.user.name}. Bấm để đăng xuất.` : 'Đăng nhập demo chỉ để lưu và xem lịch sử';
    }
    if ($('save-result')) $('save-result').title = state.user ? 'Lưu trên trình duyệt trong tài khoản demo' : 'Đăng nhập demo để lưu lịch sử';
  }
  function requestAccount(action = null) {
    stopAuto();
    updateControls();
    tickCamera();
    state.pendingAction = action;
    closeDialog('history-dialog');
    openDialog('auth-dialog');
    if ($('name-input')) $('name-input').focus();
  }
  function signIn(event) {
    event?.preventDefault();
    const name = $('name-input')?.value.trim();
    if (!name || name.length < 2 || name.length > 30) {
      $('name-input')?.setCustomValidity('Nhập tên demo từ 2 đến 30 ký tự.');
      $('name-input')?.reportValidity();
      return;
    }
    $('name-input').setCustomValidity('');
    state.user = { name, key: userKey(name) };
    updateAccount();
    closeDialog('auth-dialog');
    const action = state.pendingAction;
    state.pendingAction = null;
    notify(`Đã vào tài khoản demo ${name}. Đây chỉ là lịch sử trên trình duyệt này.`);
    if (action === 'save') saveResult();
    if (action === 'history') openHistory();
  }
  function accountClick() {
    if (!state.user) { requestAccount(); return; }
    stopAuto();
    state.user = null;
    closeDialog('history-dialog');
    closeDialog('detail-dialog');
    updateAccount();
    updateControls();
    tickCamera();
    notify('Đã đăng xuất demo. Bạn vẫn có thể nhận diện và xem quán gợi ý.');
  }

  function saveResult() {
    if (!state.result || state.busy) return;
    if (!state.user) { requestAccount('save'); return; }
    if (!state.historyReady) {
      notify('Chưa đọc được lịch sử trong trình duyệt. Không thể lưu để tránh ghi đè dữ liệu cũ.');
      return;
    }
    const result = state.result;
    const existing = state.history.find((entry) => entry.id === result.id && entry.owner === state.user.key);
    if (existing) { notify('Kết quả này đã có trong lịch sử của bạn.'); return; }
    const entry = { ...result, owner: state.user.key, savedAt: Date.now() };
    const mine = state.history.filter((record) => record.owner === state.user.key);
    if (mine.length >= 25) {
      notify('Tài khoản demo đã có 25 ảnh. Xóa một mục trong lịch sử trước khi lưu thêm.');
      return;
    }
    const proposed = [entry, ...state.history];
    try {
      localStorage.setItem(storageKey, JSON.stringify(proposed));
      state.history = proposed;
      notify('Đã lưu vào lịch sử demo trên trình duyệt này.');
    } catch {
      notify('Không thể lưu: bộ nhớ trình duyệt đầy hoặc bị chặn. Hãy xóa bớt lịch sử và thử lại.');
    }
  }

  function openHistory() {
    if (!state.user) { requestAccount('history'); return; }
    stopAuto();
    updateControls();
    tickCamera();
    renderHistory();
    openDialog('history-dialog');
  }
  function renderHistory() {
    const list = $('history-list');
    if (!list || !state.user) return;
    list.replaceChildren();
    const entries = state.history.filter((entry) => entry.owner === state.user.key).sort((a, b) => b.savedAt - a.savedAt);
    show('history-empty', entries.length === 0);
    if (!state.historyReady) setText('history-empty', 'Chưa truy cập được lịch sử trình duyệt. Lịch sử demo cần bộ nhớ cục bộ được bật.');
    else setText('history-empty', 'Bạn chưa lưu ảnh nào. Nhận diện một ảnh rồi chọn “Lưu kết quả”.');
    for (const entry of entries) {
      const card = node('article', 'history-card');
      const img = node('img', 'history-image');
      img.src = entry.imageUrl;
      img.alt = entry.dish;
      const info = node('div', 'history-info');
      info.append(node('h3', '', entry.dish));
      info.append(node('p', '', `${entry.source === 'camera' ? (entry.isSample ? 'ESP32 mô phỏng' : 'ESP32') : 'Ảnh tải lên'} · ${formatTime(entry.capturedAt)}`));
      if (entry.session?.startedAt) info.append(node('small', '', `Phiên camera ${formatTime(entry.session.startedAt)}`));
      const actions = node('div', 'history-actions');
      actions.append(button('Xem chi tiết', () => openDetail(entry)), button('Xóa', () => deleteEntry(entry.id), 'button button-ghost'));
      card.append(img, info, actions);
      list.append(card);
    }
  }
  function deleteEntry(id) {
    if (!state.user) return;
    const proposed = state.history.filter((entry) => !(entry.id === id && entry.owner === state.user.key));
    try {
      localStorage.setItem(storageKey, JSON.stringify(proposed));
      state.history = proposed;
      renderHistory();
      notify('Đã xóa mục này khỏi lịch sử demo.');
    } catch { notify('Không thể xóa lịch sử vì bộ nhớ trình duyệt đang bị chặn.'); }
  }
  function openDetail(entry) {
    if (!state.user || entry.owner !== state.user.key) return;
    const container = $('detail-content');
    if (!container) return;
    container.replaceChildren();
    const image = node('img', 'detail-image');
    image.src = entry.resultImage || entry.imageUrl;
    image.alt = `Ảnh đã lưu: ${entry.dish}`;
    const heading = node('h3', '', entry.dish);
    const meta = node('p', '', `${entry.source === 'camera' ? (entry.isSample ? 'ESP32 mô phỏng' : 'ESP32') : 'Ảnh tải lên'} · ${formatTime(entry.capturedAt)}`);
    const status = node('p', 'muted', entry.corrected ? 'Kết quả mô phỏng · tên món do bạn chọn' : `Kết quả mô phỏng · độ tin cậy mẫu ${Math.round(entry.confidence * 100)}%`);
    const actions = node('div', 'history-actions');
    actions.append(button('Xem lại quán gợi ý', () => {
      stopAuto();
      state.result = { ...entry };
      closeDialog('detail-dialog');
      closeDialog('history-dialog');
      renderResult();
      $('restaurant-list')?.scrollIntoView({ behavior: 'smooth', block: 'center' });
    }));
    container.append(image, heading, meta, status, actions);
    openDialog('detail-dialog');
  }

  function bind(id, event, handler) { $(id)?.addEventListener(event, handler); }
  function init() {
    readHistory();
    if ($('camera-device-link') && camera.baseUrl) $('camera-device-link').href = camera.baseUrl;
    bind('source-upload', 'click', () => switchSource('upload'));
    bind('source-camera', 'click', () => switchSource('camera'));
    bind('sample-select', 'click', () => useSample());
    bind('file-input', 'change', (event) => selectFile(event.target.files[0]));
    bind('detect-btn', 'click', () => runDetection(state.input, 'upload'));
    bind('camera-connect', 'click', connectCamera);
    bind('camera-toggle', 'click', toggleCamera);
    bind('camera-capture', 'click', () => captureCamera(false));
    bind('camera-auto', 'click', toggleAuto);
    bind('capture-interval', 'change', () => { if (state.autoCapture) state.nextCaptureAt = Date.now() + intervalSeconds() * 1000; tickCamera(); });
    for (const id of ['radius-filter', 'stars-filter', 'sort-filter']) bind(id, 'change', renderRestaurants);
    bind('login-open', 'click', accountClick);
    bind('auth-form', 'submit', signIn);
    bind('name-input', 'input', () => $('name-input').setCustomValidity(''));
    bind('auth-close', 'click', () => { state.pendingAction = null; closeDialog('auth-dialog'); });
    bind('auth-dialog', 'cancel', () => { state.pendingAction = null; });
    bind('save-result', 'click', saveResult);
    bind('history-open', 'click', openHistory);
    bind('history-close', 'click', () => closeDialog('history-dialog'));
    bind('detail-close', 'click', () => closeDialog('detail-dialog'));
    for (const id of ['auth-dialog', 'history-dialog', 'detail-dialog']) bind(id, 'click', (event) => { if (event.target === $(id)) { closeDialog(id); if (id === 'auth-dialog') state.pendingAction = null; } });
    const dropTarget = $('upload-panel');
    dropTarget?.addEventListener('dragover', (event) => { event.preventDefault(); dropTarget.classList.add('dragging'); });
    dropTarget?.addEventListener('dragleave', () => dropTarget.classList.remove('dragging'));
    dropTarget?.addEventListener('drop', (event) => {
      event.preventDefault();
      dropTarget.classList.remove('dragging');
      const file = event.dataTransfer?.files[0];
      if (file) selectFile(file);
    });
    useSample(false);
    switchSource('upload');
    state.result = { id: uid(), imageUrl: sample.image, resultImage: sample.resultImage || sample.image, dish: sample.dish, confidence: sample.confidence, label: sample.label, isSample: true, source: 'upload', capturedAt: Date.now(), corrected: false, session: null };
    renderResult();
    updateAccount();
    tickCamera();
    setInterval(tickCamera, 1000);
    window.addEventListener('pagehide', disconnectCamera);
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', init, { once: true });
  else init();
})();

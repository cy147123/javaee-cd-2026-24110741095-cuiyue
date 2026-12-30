/* =====================================================
 * API 封装层：统一请求、自动携带 JWT、统一异常处理
 * 页面部署在 /nfmall 下，使用相对路径即可命中接口
 * ===================================================== */

const TOKEN_KEY = 'nf_token';
const USER_KEY = 'nf_user';

function currentUser() {
  try { return JSON.parse(localStorage.getItem(USER_KEY)); } catch (e) { return null; }
}
function getToken() { return localStorage.getItem(TOKEN_KEY); }
/** 解析 JWT 过期时间，避免使用失效 token 造成页面跳转死循环 */
function tokenValid() {
  const token = getToken();
  if (!token) return false;
  try {
    const part = token.split('.')[1];
    if (!part) return false;
    const json = atob(part.replace(/-/g, '+').replace(/_/g, '/') + '==='.slice((part.length + 3) % 4));
    const payload = JSON.parse(json);
    if (!payload || !payload.exp) return true;
    return payload.exp * 1000 > Date.now();
  } catch (e) { return false; }
}
function clearLoginState() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
}
function isAdmin() { const u = currentUser(); return !!u && u.role === 'ADMIN' && tokenValid(); }

/** 退出登录：服务端清除页面访问 Cookie，前端清除本地登录态 */
async function logout() {
  try {
    await fetch('api/auth/logout', { method: 'POST', credentials: 'same-origin' });
  } catch (e) { /* 网络异常时仍清理本地状态 */ }
  clearLoginState();
  location.replace('index.html');
}
/** 页面访问兜底：未登录或 token 过期一律回登录页 */
function requireLogin() {
  if (!tokenValid()) {
    clearLoginState();
    location.replace('index.html');
    return false;
  }
  return true;
}
/** 后台页面兜底：仅 ADMIN 可访问，普通用户跳回商城前台 */
function requireAdminPage() {
  if (!requireLogin()) return false;
  if (!isAdmin()) {
    location.replace('shop.html?forbidden=1');
    return false;
  }
  return true;
}

/** 统一请求 */
async function request(path, options) {
  options = options || {};
  const headers = { 'Content-Type': 'application/json' };
  const token = getToken();
  if (token) headers['Authorization'] = 'Bearer ' + token;
  if (options.token) headers['X-Idempotent-Token'] = options.token;

  let res;
  try {
    res = await fetch(path, {
      method: options.method || 'GET',
      headers: headers,
      body: options.body ? JSON.stringify(options.body) : undefined
    });
  } catch (e) {
    throw new Error('网络异常，请检查虚拟机中的服务是否运行');
  }

  let data;
  try { data = await res.json(); } catch (e) { throw new Error('HTTP ' + res.status + ' 响应解析失败'); }

  if (res.status === 401 || data.code === 401) { logout(); throw new Error('登录已失效，请重新登录'); }
  if (res.status === 403 || data.code === 403) throw new Error('无权限：该功能仅管理员可用');
  if (data.code !== 200) throw new Error(data.message || ('请求失败 code=' + data.code));
  return data.data;
}

/* ==================== 认证 ==================== */
const authApi = {
  login: (username, password) => request('api/auth/login', { method: 'POST', body: { username, password } }),
  register: (username, password, nickname) =>
    request('api/auth/register', { method: 'POST', body: { username, password, nickname } }),
  logout: () => logout()
};

/* ==================== 前台：作品 / 分类 ==================== */
const itemApi = {
  list: (params) => {
    const p = new URLSearchParams();
    if (params) Object.keys(params).forEach(function (k) {
      if (params[k] !== '' && params[k] != null) p.append(k, params[k]);
    });
    const q = p.toString();
    return request('api/items' + (q ? '?' + q : ''));
  },
  detail: (id) => request('api/items/' + id)
};

const categoryApi = { list: () => request('api/categories') };

/* ==================== 购物车（Redis） ==================== */
const cartApi = {
  list: () => request('api/cart'),
  add: (itemId, quantity) => request('api/cart', { method: 'POST', body: { itemId: itemId, quantity: quantity } }),
  update: (itemId, quantity) => request('api/cart/' + itemId + '?quantity=' + quantity, { method: 'PUT' }),
  remove: (itemId) => request('api/cart/' + itemId, { method: 'DELETE' }),
  clear: () => request('api/cart', { method: 'DELETE' })
};

/* ==================== 订单 ==================== */
const orderApi = {
  create: (dto, idempotentToken) => request('api/orders', { method: 'POST', body: dto, token: idempotentToken }),
  myList: (page, size) => request('api/orders?page=' + (page || 1) + '&size=' + (size || 10)),
  cancel: (orderNo) => request('api/orders/' + orderNo + '/cancel', { method: 'POST' }),
  pay: (orderNo) => request('api/pay/' + orderNo, { method: 'POST' })
};

/* ==================== 后台管理（需 ADMIN 角色） ==================== */
/** 图片上传（FormData，不能用 JSON 方式） */
async function uploadImage(file) {
  const fd = new FormData();
  fd.append('file', file);
  let res;
  try {
    res = await fetch('admin/items/upload', {
      method: 'POST',
      headers: { 'Authorization': 'Bearer ' + getToken() },
      body: fd
    });
  } catch (e) { throw new Error('网络异常，上传失败'); }
  if (res.status === 401) { logout(); throw new Error('登录已失效，请重新登录'); }
  if (res.status === 403) throw new Error('无权限：该功能仅管理员可用');
  const data = await res.json();
  if (data.code === 401) { logout(); throw new Error('登录已失效，请重新登录'); }
  if (data.code === 403) throw new Error('无权限：该功能仅管理员可用');
  if (data.code !== 200) throw new Error(data.message || '上传失败');
  return data.data; // 形如 /upload/2026/11/02/xxx.jpg
}

const adminApi = {
  itemPage: (page, size, keyword) => request('admin/items?page=' + (page || 1) + '&size=' + (size || 10) +
    (keyword ? '&keyword=' + encodeURIComponent(keyword) : '')),
  itemCreate: (item) => request('admin/items', { method: 'POST', body: item }),
  itemUpdate: (item) => request('admin/items', { method: 'PUT', body: item }),
  itemChangeStatus: (id, status) => request('admin/items/' + id + '/status?status=' + status, { method: 'PUT' }),
  itemDelete: (id) => request('admin/items/' + id, { method: 'DELETE' }),
  orderPage: (page, size, status) => request('admin/orders?page=' + (page || 1) + '&size=' + (size || 10) +
    (status != null && status !== '' ? '&status=' + status : '')),
  orderShip: (id, dto) => request('admin/orders/' + id + '/ship', { method: 'POST', body: dto || undefined }),
  orderDelivery: (orderNo) => request('api/orders/' + encodeURIComponent(orderNo) + '/delivery'),
  userPage: (page, size) => request('admin/users?page=' + (page || 1) + '&size=' + (size || 10)),
  userChangeStatus: (id, status) => request('admin/users/' + id + '/status?status=' + status, { method: 'PUT' })
};

/* ==================== 工具函数 ==================== */
/* 服务端资源地址（兼容 /nfmall 子上下文与根部署） */
function assetUrl(path) {
  if (!path) return '';
  if (path.indexOf('data:') === 0 || path.indexOf('http') === 0) return path;
  const base = location.pathname.replace(/\/[^/]*$/, '');
  return path.charAt(0) === '/' ? base + path : base + '/' + path;
}
function escapeHtml(str) {
  if (str == null) return '';
  return String(str).replace(/[&<>"']/g, function (c) {
    return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
  });
}
function money(v) { return '¥' + Number(v || 0).toFixed(2); }
function statusTag(status) {
  const map = {
    0: ['待支付', 'orange'], 1: ['已支付', 'blue'], 2: ['已取消', 'gray'],
    3: ['已发货', 'green'], 4: ['已完成', 'green']
  };
  const s = map[status] || ['未知', 'gray'];
  return '<span class="tag ' + s[1] + '">' + s[0] + '</span>';
}
function toast(msg, type) {
  const el = document.createElement('div');
  el.className = 'toast ' + (type || '');
  el.textContent = msg;
  document.body.appendChild(el);
  setTimeout(function () { el.remove(); }, 2200);
}
/** 生成幂等 token（下单防重复提交） */
function uuid() {
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, function (c) {
    const r = Math.random() * 16 | 0;
    const v = c === 'x' ? r : (r & 0x3 | 0x8);
    return v.toString(16);
  });
}

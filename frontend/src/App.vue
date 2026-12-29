<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { api, post, setToken } from './api'
const user = ref(null), username = ref(''), password = ref('')
const tab = ref('overview'), busy = ref(false), error = ref(''), notice = ref('')
const summary = ref({ residents: 0, active: 0, beds: 0, records: 0 })
const residents = ref([]), beds = ref([]), stays = ref([]), records = ref([])
const dialog = ref(''), form = ref({}), search = ref('')
const nav = [
  { id: 'overview', label: '运营概览', icon: '◫' },
  { id: 'residents', label: '住户管理', icon: '♙' },
  { id: 'beds', label: '床位管理', icon: '▤' },
  { id: 'stays', label: '入住登记', icon: '⇄' },
  { id: 'records', label: '护理记录', icon: '▧' }
]
const title = computed(() => nav.find(n => n.id === tab.value)?.label)
const admin = computed(() => user.value?.role === 'ADMIN')
const residentName = id => residents.value.find(r => r.id === id)?.name || '#' + id
const bedName = id => beds.value.find(b => b.id === id)?.label || '#' + id
const filtered = computed(() => residents.value.filter(r => r.name.toLowerCase().includes(search.value.toLowerCase())))
const available = computed(() => beds.value.filter(b => !b.occupied))
const eligible = computed(() => residents.value.filter(r => r.status !== 'ACTIVE'))
const activeResidents = computed(() => residents.value.filter(r => r.status === 'ACTIVE'))
const date = value => value ? new Date(value).toLocaleString('zh-CN', { hour12: false }) : '—'
const statusText = s => ({ WAITING: '待入住', ACTIVE: '在住', DISCHARGED: '已离院' }[s] || s)
async function load() {
  const all = []
  for (let offset = 0; ; offset += 100) {
    const page = await api('/residents?limit=100&offset=' + offset)
    all.push(...page)
    if (page.length < 100) break
  }
  const data = await Promise.all(['/summary', '/beds', '/stays', '/records'].map(p => api(p)))
  residents.value = all
  ;[summary.value, beds.value, stays.value, records.value] = data
}
function reset() {
  setToken('')
  user.value = null
  residents.value = []; beds.value = []; stays.value = []; records.value = []
  dialog.value = ''; tab.value = 'overview'; password.value = ''
}
function expired() { reset(); error.value = '会话已过期，请重新登录。' }
onMounted(() => window.addEventListener('session-expired', expired))
onUnmounted(() => window.removeEventListener('session-expired', expired))
async function login() {
  busy.value = true; error.value = ''
  try {
    const result = await post('/login', { username: username.value.trim(), password: password.value })
    setToken(result.token); user.value = result; password.value = ''
    await load()
  } catch (e) { error.value = e.message }
  finally { busy.value = false }
}
async function logout() {
  try { await post('/logout') } catch { /* Local session is cleared even if the server is unavailable. */ }
  reset(); notice.value = ''; error.value = ''
}
function open(kind, id) {
  error.value = ''; notice.value = ''; dialog.value = kind
  form.value = { name: '', careLevel: 2, label: '', residentId: '', bedId: '', note: '', stayId: id }
}
function editResident(r) {
  open('editResident')
  form.value = { ...r }
}
function editBed(b) {
  open('editBed')
  form.value = { ...b }
}
async function submit() {
  if (busy.value) return
  busy.value = true; error.value = ''
  try {
    const f = form.value
    const put = (path, body) => api(path, { method: 'PUT', body: JSON.stringify(body) })
    if (dialog.value === 'editResident') await put('/residents/' + f.id, { name: f.name, careLevel: Number(f.careLevel) })
    if (dialog.value === 'editBed') await put('/beds/' + f.id, { label: f.label })
    if (dialog.value === 'resident') await post('/residents', { name: f.name, careLevel: Number(f.careLevel) })
    if (dialog.value === 'bed') await post('/beds', { label: f.label })
    if (dialog.value === 'admit') await post('/stays', { residentId: Number(f.residentId), bedId: Number(f.bedId) })
    if (dialog.value === 'record') await post('/records', { residentId: Number(f.residentId), note: f.note })
    if (dialog.value === 'discharge') await post('/stays/' + f.stayId + '/discharge')
    dialog.value = ''; notice.value = '操作已完成。'
    await load()
  } catch (e) { error.value = e.message }
  finally { busy.value = false }
}
function navigate(id) { tab.value = id; error.value = ''; notice.value = '' }
</script>

<template>
  <main v-if="!user" class="login-page">
    <section class="login-card">
      <div class="brand-mark">颐</div>
      <p class="eyebrow">CARE CENTER OPERATIONS</p>
      <h1>颐护运营管理</h1>
      <p class="muted">登录以管理住户、床位与护理工作。</p>
      <form @submit.prevent="login" class="stack">
        <label>账号<input v-model="username" required autocomplete="username" placeholder="admin 或 nurse"></label>
        <label>密码<input v-model="password" required type="password" autocomplete="current-password"></label>
        <p v-if="error" class="error" role="alert">{{ error }}</p>
        <button :disabled="busy">{{ busy ? '登录中…' : '登录工作台' }}</button>
      </form>
    </section>
  </main>
  <div v-else class="shell">
    <aside>
      <div class="brand"><div class="brand-mark">颐</div><div><strong>颐护</strong><small>运营管理系统</small></div></div>
      <p class="side-label">工作空间</p>
      <nav><button v-for="n in nav" :key="n.id" :class="{ selected: tab === n.id }" @click="navigate(n.id)"><span>{{ n.icon }}</span>{{ n.label }}</button></nav>
      <div class="account"><strong>{{ user.username }}</strong><small>{{ admin ? '管理员' : '护理人员' }}</small><button class="ghost" @click="logout">退出登录</button></div>
    </aside>
    <main class="content">
      <header><div><p class="eyebrow">CARE CENTER / WORKSPACE</p><h1>{{ title }}</h1></div><button class="secondary" :disabled="busy" @click="load().catch(e => error = e.message)">刷新数据</button></header>
      <p v-if="error && !dialog" class="error" role="alert">{{ error }}</p>
      <p v-if="notice" class="success" role="status">{{ notice }}</p>
      <template v-if="tab === 'overview'">
        <section class="metrics">
          <article v-for="m in [{label:'住户总数',value:summary.residents},{label:'当前在住',value:summary.active},{label:'空闲床位',value:summary.beds-summary.active},{label:'护理记录',value:summary.records}]" :key="m.label">
            <span>{{ m.label }}</span><strong>{{ m.value }}</strong>
          </article>
        </section>
        <section class="panel"><div class="panel-head"><h2>近期护理记录</h2><button class="secondary" @click="navigate('records')">查看全部</button></div>
          <div v-if="!records.length" class="empty">暂无护理记录</div>
          <div v-for="r in records.slice(0, 5)" :key="r.id" class="list-row"><div><strong>{{ residentName(r.residentId) }}</strong><p>{{ r.note }}</p></div><small>{{ date(r.createdAt) }}</small></div>
        </section>
      </template>
      <section v-if="tab === 'residents'" class="panel">
        <div class="panel-head"><h2>住户档案</h2><button v-if="admin" @click="open('resident')">新增住户</button></div>
        <input class="search" v-model="search" placeholder="搜索住户姓名" aria-label="搜索住户姓名">
        <div class="table-wrap"><table><thead><tr><th>编号</th><th>姓名</th><th>护理等级</th><th>状态</th><th v-if="admin">操作</th></tr></thead><tbody>
          <tr v-for="r in filtered" :key="r.id"><td>#{{ r.id }}</td><td>{{ r.name }}</td><td>等级 {{ r.careLevel }}</td><td><span class="badge">{{ statusText(r.status) }}</span></td><td v-if="admin"><button class="secondary" @click="editResident(r)">编辑</button></td></tr>
        </tbody></table></div><p v-if="!filtered.length" class="empty">暂无匹配住户</p>
      </section>
      <section v-if="tab === 'beds'" class="panel">
        <div class="panel-head"><h2>床位列表</h2><button v-if="admin" @click="open('bed')">新增床位</button></div>
        <div class="table-wrap"><table><thead><tr><th>编号</th><th>床位</th><th>状态</th><th v-if="admin">操作</th></tr></thead><tbody>
          <tr v-for="b in beds" :key="b.id"><td>#{{ b.id }}</td><td>{{ b.label }}</td><td><span class="badge">{{ b.occupied ? '使用中' : '空闲' }}</span></td><td v-if="admin"><button class="secondary" @click="editBed(b)">编辑</button></td></tr>
        </tbody></table></div><p v-if="!beds.length" class="empty">暂无床位</p>
      </section>
      <section v-if="tab === 'stays'" class="panel">
        <div class="panel-head"><h2>入住与离院</h2><button v-if="admin" @click="open('admit')">办理入住</button></div>
        <div class="table-wrap"><table><thead><tr><th>住户</th><th>床位</th><th>入住时间</th><th>状态</th><th>操作</th></tr></thead><tbody>
          <tr v-for="s in stays" :key="s.id"><td>{{ residentName(s.residentId) }}</td><td>{{ bedName(s.bedId) }}</td><td>{{ date(s.admittedAt) }}</td><td>{{ s.dischargedAt ? '已离院' : '在住' }}</td><td><button v-if="admin && !s.dischargedAt" class="secondary" @click="open('discharge', s.id)">办理离院</button><span v-else>—</span></td></tr>
        </tbody></table></div><p v-if="!stays.length" class="empty">暂无入住记录</p>
      </section>
      <section v-if="tab === 'records'" class="panel">
        <div class="panel-head"><h2>护理记录</h2><button @click="open('record')">新增记录</button></div>
        <div v-for="r in records" :key="r.id" class="list-row"><div><strong>{{ residentName(r.residentId) }}</strong><p>{{ r.note }}</p></div><small>{{ r.author }} · {{ date(r.createdAt) }}</small></div>
        <p v-if="!records.length" class="empty">暂无护理记录</p>
      </section>
    </main>
    <div v-if="dialog" class="overlay" @click.self="!busy && (dialog = '')">
      <section class="modal" role="dialog" aria-modal="true" aria-labelledby="dialog-title">
        <h2 id="dialog-title">{{ {resident:'新增住户',bed:'新增床位',editResident:'编辑住户',editBed:'编辑床位',admit:'办理入住',record:'新增护理记录',discharge:'确认离院'}[dialog] }}</h2>
        <form class="stack" @submit.prevent="submit">
          <template v-if="dialog === 'resident' || dialog === 'editResident'"><label>姓名<input v-model="form.name" required maxlength="80"></label><label>护理等级<select v-model="form.careLevel"><option v-for="n in 3" :key="n" :value="n">等级 {{ n }}</option></select></label></template>
          <label v-if="dialog === 'bed' || dialog === 'editBed'">床位编号<input v-model="form.label" required maxlength="40"></label>
          <label v-if="dialog === 'admit' || dialog === 'record'">住户<select v-model="form.residentId" required><option disabled value="">请选择</option><option v-for="r in (dialog === 'admit' ? eligible : activeResidents)" :key="r.id" :value="r.id">{{ r.name }}</option></select></label>
          <label v-if="dialog === 'admit'">空闲床位<select v-model="form.bedId" required><option disabled value="">请选择</option><option v-for="b in available" :key="b.id" :value="b.id">{{ b.label }}</option></select></label>
          <label v-if="dialog === 'record'">护理内容<textarea v-model="form.note" required maxlength="500" rows="4"></textarea></label>
          <p v-if="dialog === 'discharge'">确认后将释放该住户的床位。</p>
          <p v-if="error" class="error" role="alert">{{ error }}</p>
          <div class="actions"><button type="button" class="secondary" :disabled="busy" @click="dialog = ''; error = ''">取消</button><button :disabled="busy">{{ busy ? '提交中…' : '确认' }}</button></div>
        </form>
      </section>
    </div>
  </div>
</template>

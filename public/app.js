const page = document.body.dataset.page;
let me = null;

const escapeHtml = (value) => String(value ?? "")
  .replaceAll("&", "&amp;").replaceAll("<", "&lt;").replaceAll(">", "&gt;")
  .replaceAll('"', "&quot;").replaceAll("'", "&#039;");

// Hiển thị văn bản có khối code ```lang ... ``` (chuẩn TXT v2): phần còn lại được escape, khối code thành <pre><code>.
const richText = (value) => String(value ?? "")
  .split(/```[^\n]*\n([\s\S]*?)\n?```/g)
  .map((part, index) => index % 2 ? `<pre class="code"><code>${escapeHtml(part)}</code></pre>` : escapeHtml(part))
  .join("");

// Báo cáo nhập/kiểm tra: số liệu + danh sách lỗi và cảnh báo kèm dòng và mã lỗi.
function importReportHtml(report) {
  const item = (issue) => `<li><code>${escapeHtml(issue.code)}</code> ${issue.line ? `dòng ${issue.line}` : issue.block ? `block ${issue.block}` : "file"}${issue.line && issue.block ? ` (block ${issue.block})` : ""}: ${escapeHtml(issue.reason)}</li>`;
  const summary = report.dryRun
    ? `Kiểm tra (chưa lưu): ${report.imported} câu sẽ thêm, ${report.updated} sẽ cập nhật, ${report.skipped} bỏ qua`
    : `Đã nhập ${report.imported} câu mới, cập nhật ${report.updated}, bỏ qua ${report.skipped}`;
  return `<strong>${summary}, ${report.errors.length} lỗi, ${report.warnings.length} cảnh báo.</strong>`
    + (report.errors.length ? `<ul class="issues">${report.errors.map(item).join("")}</ul>` : "")
    + (report.warnings.length ? `<details><summary>${report.warnings.length} cảnh báo</summary><ul class="issues">${report.warnings.map(item).join("")}</ul></details>` : "");
}

async function api(path, options = {}) {
  const response = await fetch(path, {
    credentials: "same-origin",
    ...options,
    headers: options.body instanceof FormData ? (options.headers || {}) : {
      "Content-Type": "application/json",
      ...(options.headers || {})
    }
  });
  if (response.status === 204) return null;
  const data = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(data.error || `Lỗi ${response.status}`);
  return data;
}

function showMessage(element, message, error = false) {
  element.textContent = message;
  element.className = `message show${error ? " error" : ""}`;
}

function nav() {
  const links = [
    ["dashboard", "/dashboard.html", "Tổng quan"],
    ["courses", "/courses.html", "Môn học"],
    ["exams", "/exams.html", "Đề thi"]
  ];
  if (me.role === "ADMIN") links.splice(2, 0, ["bank", "/bank.html", "Ngân hàng"], ["exam-new", "/exam-new.html", "Tạo đề"]);
  document.querySelector("#nav").innerHTML = `
    <header class="topbar">
      <a class="brand" href="/dashboard.html">Smart<span>Exam</span></a>
      <nav>${links.map(([key, href, label]) => `<a class="${page === key ? "active" : ""}" href="${href}">${label}</a>`).join("")}</nav>
      <div class="account"><span class="account-name">${escapeHtml(me.username)} · ${me.role === "ADMIN" ? "Admin" : "Sinh viên"}</span><button class="icon-btn" id="logout" title="Đăng xuất" aria-label="Đăng xuất">↪</button></div>
    </header>`;
  document.querySelector("#logout").addEventListener("click", async () => {
    await api("/api/logout", { method: "POST" });
    location.href = "/";
  });
}

function examTable(exams) {
  if (!exams.length) return `<div class="empty">Chưa có đề thi nào được Admin phát hành.</div>`;
  return `<div class="table-wrap"><table><thead><tr><th>Đề thi</th><th>Số câu</th><th>Thời gian</th><th>Trạng thái</th><th></th></tr></thead><tbody>${exams.map(exam => {
    // Đề thi (EXAM) chỉ làm 1 lượt; đề luyện tập (PRACTICE) làm lại được, điểm hiện là điểm cao nhất.
    const isExamMode = exam.mode === "EXAM";
    const modeBadge = `<span class="badge ${isExamMode ? "tf" : ""}" style="margin-left:6px">${isExamMode ? "Thi · 1 lượt" : "Luyện tập"}</span>`;
    const scoreLabel = exam.score == null ? "" : ` · ${exam.score.toFixed(2)} điểm${isExamMode ? "" : " (cao nhất)"}`;
    const status = me.role === "ADMIN" ? `<span class="badge">Đã phát hành</span>` : exam.attemptId ? `<span class="badge">Đã nộp${scoreLabel}</span>` : `<span class="badge pending">Chưa làm</span>`;
    const canStart = !(isExamMode && exam.attemptId);
    const actions = me.role === "ADMIN" ? `<a class="btn small secondary" href="/exam-take.html?id=${exam.id}">Xem trước</a>` : `${exam.attemptId ? `<a class="btn small secondary" href="/result.html?attemptId=${exam.attemptId}">Xem kết quả</a>` : ""}${canStart ? `<a class="btn small" href="/exam-take.html?id=${exam.id}">${exam.attemptId ? "Làm lại" : "Làm bài"}</a>` : ""}`;
    const audience = exam.targetStudentId ? `<span class="badge tf" style="margin-left:6px">${escapeHtml(exam.audienceLabel)}</span>` : "";
    return `<tr><td><strong>${escapeHtml(exam.title)}</strong>${modeBadge}${audience}<div class="muted">Tạo ngày ${new Date(exam.createdAt).toLocaleDateString("vi-VN")}</div></td><td>${exam.questionCount}</td><td>${Math.round(exam.timeLimitSec / 60)} phút</td><td>${status}</td><td><div style="display:flex;gap:7px;flex-wrap:wrap">${actions}</div></td></tr>`;
  }).join("")}</tbody></table></div>`;
}

async function authPage() {
  try { await api("/api/me"); location.href = "/dashboard.html"; return; } catch (_) { }
  let mode = "login";
  const tabs = [...document.querySelectorAll(".auth-tabs button")];
  tabs.forEach(tab => tab.addEventListener("click", () => {
    mode = tab.dataset.mode;
    tabs.forEach(item => item.classList.toggle("active", item === tab));
    document.querySelector("#auth-title").textContent = mode === "login" ? "Đăng nhập" : "Tạo tài khoản";
    document.querySelector("#password").autocomplete = mode === "login" ? "current-password" : "new-password";
    document.querySelector("#auth-message").className = "message";
  }));
  document.querySelector("#auth-form").addEventListener("submit", async event => {
    event.preventDefault();
    const message = document.querySelector("#auth-message");
    try {
      await api(`/api/${mode}`, { method: "POST", body: JSON.stringify(Object.fromEntries(new FormData(event.target))) });
      location.href = "/dashboard.html";
    } catch (error) { showMessage(message, error.message, true); }
  });
}

async function dashboardPage() {
  const isAdmin = me.role === "ADMIN";
  const [data, exams, students] = await Promise.all([api(`/api/stats/${me.id}`), api("/api/exams"), isAdmin ? api("/api/students") : Promise.resolve([])]);
  const primary = document.querySelector("#dashboard-primary");
  if (me.role === "ADMIN") { primary.href = "/exam-new.html"; primary.textContent = "+ Tạo đề mới"; }
  const progress = data.profile.progress || [];
  const attempted = data.attempts.length;
  const average = attempted ? data.attempts.reduce((sum, item) => sum + item.score, 0) / attempted : 0;
  const weakest = data.weakest[0];
  const nextAction = `<a class="btn" href="/exams.html">Chọn đề để luyện tập</a>`;
  // Admin không làm bài nên thống kê của chính Admin luôn trống: hiển thị bảng sinh viên thay thế.
  const studentTable = `<div class="panel"><h2>Sinh viên</h2>${students.length ? `<div class="table-wrap"><table><thead><tr><th>Sinh viên</th><th>Lượt làm</th><th>Topic yếu nhất</th><th></th></tr></thead><tbody>${students.map(student => `<tr><td><strong>${escapeHtml(student.username)}</strong></td><td>${student.attemptCount}</td><td>${student.weakestTopic ? `${escapeHtml(student.weakestTopic)} (${Math.round(student.weakestMastery * 100)}%)` : `<span class="muted">Chưa có dữ liệu</span>`}</td><td>${student.attemptCount ? `<a class="btn small" href="/exam-new.html?strategy=WEAKNESS&studentId=${student.id}">Tạo đề phần yếu</a>` : `<a class="btn small secondary" href="/exam-new.html?studentId=${student.id}">Giao đề riêng</a>`}</td></tr>`).join("")}</tbody></table></div>` : `<div class="empty">Chưa có tài khoản sinh viên.</div>`}</div>`;
  document.querySelector("#dashboard").innerHTML = `
    <section class="grid three" style="margin-bottom:18px">
      <div class="metric"><small>Câu đã duyệt</small><strong>${data.approvedQuestions}</strong></div>
      <div class="metric"><small>Lượt làm bài</small><strong>${attempted}</strong></div>
      <div class="metric"><small>Điểm trung bình</small><strong>${average.toFixed(1)}</strong></div>
    </section>
    ${isAdmin ? studentTable : `    <section class="grid two">
      <div class="panel"><h2>Mức độ thành thạo</h2>${progress.map(item => `
        <div class="progress-row"><span>${escapeHtml(item.topicName)}</span><div class="progress-track"><div class="progress-fill" style="width:${Math.round(item.mastery * 100)}%"></div></div><strong>${Math.round(item.mastery * 100)}%</strong></div>`).join("")}</div>
      <div class="panel"><h2>Ưu tiên tiếp theo</h2>${weakest ? `<p><strong>${escapeHtml(weakest.topicName)}</strong></p><p class="muted">Mức hiện tại ${Math.round(weakest.mastery * 100)}%</p>${nextAction}` : `<div class="empty">Chưa có dữ liệu làm bài.</div>`}
        <h3 style="margin-top:28px">Lịch sử gần đây</h3>${data.attempts.slice(0, 5).map(item => `<a href="/result.html?attemptId=${item.id}" style="display:flex;justify-content:space-between;padding:9px 0;border-bottom:1px solid var(--line)"><span>${new Date(item.submittedAt).toLocaleDateString("vi-VN")}</span><strong>${item.score.toFixed(2)} điểm</strong></a>`).join("") || `<div class="empty">Chưa có lượt nộp.</div>`}</div>
    </section>`}
    <section class="panel" style="margin-top:18px"><div style="display:flex;justify-content:space-between;gap:16px;align-items:center;margin-bottom:14px"><h2 style="margin:0">Đề thi gần đây</h2><a class="btn small secondary" href="/exams.html">Xem tất cả</a></div>
      ${examTable(exams.slice(0, 5))}
    </section>
    ${isAdmin ? "" : `<section class="panel" style="margin-top:18px"><h2>Thành thạo theo tag</h2><div class="grid three">${data.tagProgress.map(item => `<div><div style="display:flex;justify-content:space-between"><strong>${escapeHtml(item.tagName)}</strong><span>${Math.round(item.mastery*100)}%</span></div><div class="progress-track" style="margin-top:8px"><div class="progress-fill" style="width:${Math.round(item.mastery*100)}%"></div></div></div>`).join("")}</div></section>`}`;
}

async function examsPage() {
  const exams = await api("/api/exams");
  if (me.role !== "ADMIN") document.querySelector("#exam-create").remove();
  document.querySelector("#exams").innerHTML = `<section class="panel">${examTable(exams)}</section>`;
}

async function coursesPage() {
  const [courses, topics, tags] = await Promise.all([api("/api/courses"), api("/api/topics"), api("/api/tags")]);
  const admin = me.role === "ADMIN" ? `<section class="panel" style="margin-bottom:18px"><h2>Quản trị danh mục</h2><div class="grid three"><form id="course-create"><div class="field"><label>Mã môn (dùng cho #COURSE)</label><input name="code" placeholder="IT3100" pattern="[A-Za-z0-9_-]{1,20}"></div><div class="field"><label>Tên môn</label><input name="name" required></div><button class="btn small">+ Môn học</button></form><form id="topic-create"><div class="field"><label>Môn học</label><select name="courseId">${courses.map(c=>`<option value="${c.id}">${escapeHtml(c.name)}</option>`).join("")}</select></div><div class="field"><label>Mã topic</label><input name="name" required></div><div class="field"><label>Thứ tự</label><input name="orderIndex" type="number" min="0" required></div><button class="btn small">+ Topic</button></form><form id="tag-create"><div class="field"><label>Tên tag</label><input name="name" required></div><div class="field"><label>Loại</label><select name="type"><option>SKILL</option><option>EXAM</option></select></div><button class="btn small">+ Tag</button></form></div><h3 style="margin-top:22px">Tags</h3><div class="tags">${tags.map(tag=>`<span class="badge">${escapeHtml(tag.name)} <button class="tag-delete" data-id="${tag.id}" title="Xóa" style="border:0;background:transparent;cursor:pointer">×</button></span>`).join("")}</div></section>` : "";
  document.querySelector("#courses").innerHTML = admin + courses.map(course => `
    <section class="panel" style="margin-bottom:18px"><div style="display:flex;justify-content:space-between;gap:15px;align-items:center"><div><span class="badge">Đang mở</span><h2 style="margin-top:8px">${escapeHtml(course.name)}</h2><div class="muted">Mã môn: <code>${escapeHtml(course.code)}</code></div></div><div style="display:flex;gap:7px;align-items:center"><strong>${topics.filter(t => t.courseId === course.id).length} chủ đề</strong>${me.role === "ADMIN" ? `<button class="btn small secondary course-edit" data-id="${course.id}">Sửa</button><button class="btn small danger course-delete" data-id="${course.id}">×</button>` : ""}</div></div>
    <div class="table-wrap"><table><thead><tr><th>Thứ tự</th><th>Mã chủ đề</th><th>Phạm vi</th>${me.role === "ADMIN" ? "<th></th>" : ""}</tr></thead><tbody>${topics.filter(t => t.courseId === course.id).map(topic => `<tr><td>${String(topic.orderIndex).padStart(2, "0")}</td><td><strong>${escapeHtml(topic.name)}</strong></td><td>${topic.orderIndex <= 6 ? "Giữa kỳ" : topic.orderIndex === 7 ? "Giữa kỳ / Cuối kỳ" : "Cuối kỳ"}</td>${me.role === "ADMIN" ? `<td><button class="btn small secondary topic-edit" data-id="${topic.id}">Sửa</button> <button class="btn small danger topic-delete" data-id="${topic.id}">×</button></td>` : ""}</tr>`).join("")}</tbody></table></div></section>`).join("");
  if (me.role === "ADMIN") {
    document.querySelector("#course-create").addEventListener("submit",async event=>{event.preventDefault();await api("/api/courses",{method:"POST",body:JSON.stringify(Object.fromEntries(new FormData(event.target)))});coursesPage();});
    document.querySelector("#topic-create").addEventListener("submit",async event=>{event.preventDefault();const value=Object.fromEntries(new FormData(event.target));value.courseId=Number(value.courseId);value.orderIndex=Number(value.orderIndex);await api("/api/topics",{method:"POST",body:JSON.stringify(value)});coursesPage();});
    document.querySelector("#tag-create").addEventListener("submit",async event=>{event.preventDefault();await api("/api/tags",{method:"POST",body:JSON.stringify(Object.fromEntries(new FormData(event.target)))});coursesPage();});
    document.querySelectorAll(".course-edit").forEach(button=>button.addEventListener("click",async()=>{const current=courses.find(c=>c.id===Number(button.dataset.id));const name=prompt("Tên môn học",current.name);if(name){await api(`/api/courses/${current.id}`,{method:"PUT",body:JSON.stringify({name})});coursesPage();}}));
    document.querySelectorAll(".topic-edit").forEach(button=>button.addEventListener("click",async()=>{const current=topics.find(t=>t.id===Number(button.dataset.id));const name=prompt("Mã topic",current.name);if(name){const orderIndex=Number(prompt("Thứ tự",current.orderIndex));await api(`/api/topics/${current.id}`,{method:"PUT",body:JSON.stringify({name,orderIndex})});coursesPage();}}));
    document.querySelectorAll(".course-delete").forEach(button=>button.addEventListener("click",async()=>{if(confirm("Xóa môn học và toàn bộ topic liên quan?")){await api(`/api/courses/${button.dataset.id}`,{method:"DELETE"});coursesPage();}}));
    document.querySelectorAll(".topic-delete").forEach(button=>button.addEventListener("click",async()=>{if(confirm("Xóa topic này?")){await api(`/api/topics/${button.dataset.id}`,{method:"DELETE"});coursesPage();}}));
    document.querySelectorAll(".tag-delete").forEach(button=>button.addEventListener("click",async()=>{if(confirm("Xóa tag này?")){await api(`/api/tags/${button.dataset.id}`,{method:"DELETE"});coursesPage();}}));
  }
}

async function bankPage() {
  const host = document.querySelector("#bank");
  let loadedQuestions = [];
  if (me.role !== "ADMIN") document.querySelector("#open-import").style.display = "none";
  const [topics, tags] = await Promise.all([api("/api/topics"), api("/api/tags")]);
  host.innerHTML = `
    <section class="panel" style="margin-bottom:18px"><form id="filters" class="grid three">
      <div class="field" style="margin:0"><label>Chủ đề</label><select name="topicId"><option value="">Tất cả</option>${topics.map(t => `<option value="${t.id}">${escapeHtml(t.name)}</option>`).join("")}</select></div>
      <div class="field" style="margin:0"><label>Trạng thái</label><select name="status"><option value="">Tất cả</option><option value="APPROVED">Đã duyệt</option><option value="PENDING">Chờ duyệt</option></select></div>
      <div class="field" style="margin:0"><label>Dạng câu</label><select name="qtype"><option value="">Tất cả</option><option value="MCQ">MCQ</option><option value="TF">Đúng / Sai</option></select></div>
    </form></section>
    <section id="import-panel" class="panel" style="display:none;margin-bottom:18px"><h2>Nhập TXT / JSON</h2><div class="grid two"><form id="upload-form"><div class="field"><label>Chọn file</label><input name="file" type="file" accept=".txt,.json" required></div><div style="display:flex;gap:8px;flex-wrap:wrap"><button class="btn secondary" type="submit" data-dry="1">Kiểm tra trước (không lưu)</button><button class="btn" type="submit">Tải lên và nhập</button></div></form><form id="paste-form"><div class="field"><label>Nội dung chuẩn</label><textarea name="content" required></textarea></div><div style="display:flex;gap:8px;flex-wrap:wrap"><button class="btn secondary" type="submit" data-dry="1">Kiểm tra trước (không lưu)</button><button class="btn" type="submit">Nhập nội dung</button></div></form></div><div id="import-message" class="message"></div></section>
    <section class="panel"><div id="question-list"></div></section>
    <dialog id="edit-dialog"><div class="dialog-head"><h2>Sửa câu hỏi</h2><button class="icon-btn" id="close-edit" type="button" title="Đóng">×</button></div><form id="edit-form" class="dialog-body"><div class="field"><label>JSON câu hỏi</label><textarea name="question" style="min-height:420px" required></textarea></div><div id="edit-message" class="message"></div><button class="btn" type="submit">Lưu thay đổi</button></form></dialog>`;
  const topicNames = new Map(topics.map(topic => [topic.id, topic.name]));
  const canonical = question => {
    const common = { ...(question.externalId ? { id: question.externalId } : {}), ...(question.source ? { source: question.source } : {}), topic: topicNames.get(question.topicId), type: question.qtype, content: question.content, difficulty: question.difficulty, tags: question.tags, analysis: question.analysis, hint: question.hint, reasoning: question.reasoning, solution: question.solution };
    if (question.qtype === "MCQ") return { ...common, options: question.options.map(option => option.text), answer: question.correctIndex, explanations: Object.fromEntries(question.options.map((option,index) => ["ABCD"[index], option.explanation]).filter(([,value]) => value)) };
    return { ...common, statements: question.statements.map(statement => ({ text: statement.text, answer: statement.answer, explanation: statement.explanation })) };
  };
  const load = async () => {
    const query = new URLSearchParams(new FormData(document.querySelector("#filters")));
    [...query.entries()].forEach(([key, value]) => { if (!value) query.delete(key); });
    const questions = await api(`/api/questions?${query}`); loadedQuestions = questions;
    document.querySelector("#question-list").innerHTML = questions.length ? `<div class="table-wrap"><table><thead><tr><th>ID</th><th>Câu hỏi</th><th>Dạng</th><th>Tags</th><th>Trạng thái</th>${me.role === "ADMIN" ? "<th></th>" : ""}</tr></thead><tbody>${questions.map(question => `<tr><td>#${question.id}${question.externalId ? `<div class="muted">${escapeHtml(question.externalId)}</div>` : ""}</td><td><strong>${escapeHtml(question.content)}</strong><div class="muted">Độ khó ${question.difficulty}${question.source ? ` · ${escapeHtml(question.source)}` : ""}</div></td><td><span class="badge ${question.qtype === "TF" ? "tf" : ""}">${question.qtype}</span></td><td><div class="tags">${question.tags.map(tag => `<span class="badge">${escapeHtml(tag)}</span>`).join("")}</div></td><td><span class="badge ${question.status === "PENDING" ? "pending" : ""}">${question.status}</span></td>${me.role === "ADMIN" ? `<td><div style="display:flex;gap:6px">${question.status === "PENDING" ? `<button class="btn small approve" data-id="${question.id}">Duyệt</button>` : ""}<button class="btn small secondary edit" data-id="${question.id}">Sửa</button><button class="btn small danger remove" data-id="${question.id}" title="Xóa">×</button></div></td>` : ""}</tr>`).join("")}</tbody></table></div>` : `<div class="empty">Không có câu hỏi phù hợp.</div>`;
    document.querySelectorAll(".approve").forEach(button => button.addEventListener("click", async () => { await api(`/api/questions/${button.dataset.id}`, { method: "PUT", body: JSON.stringify({ status: "APPROVED" }) }); load(); }));
    document.querySelectorAll(".edit").forEach(button => button.addEventListener("click", () => { const question=loadedQuestions.find(item=>item.id===Number(button.dataset.id));const dialog=document.querySelector("#edit-dialog");dialog.dataset.id=button.dataset.id;document.querySelector('#edit-form textarea').value=JSON.stringify(canonical(question),null,2);document.querySelector("#edit-message").className="message";dialog.showModal(); }));
    document.querySelectorAll(".remove").forEach(button => button.addEventListener("click", async () => { if (confirm("Xóa câu hỏi này?")) { await api(`/api/questions/${button.dataset.id}`, { method: "DELETE" }); load(); } }));
  };
  document.querySelector("#filters").addEventListener("change", load);
  if (me.role === "ADMIN") {
    document.querySelector("#close-edit").addEventListener("click",()=>document.querySelector("#edit-dialog").close());
    document.querySelector("#edit-form").addEventListener("submit",async event=>{event.preventDefault();const message=document.querySelector("#edit-message");try{const question=JSON.parse(new FormData(event.target).get("question"));await api(`/api/questions/${document.querySelector("#edit-dialog").dataset.id}`,{method:"PUT",body:JSON.stringify({question})});document.querySelector("#edit-dialog").close();load();}catch(error){showMessage(message,error.message,true);}});
    document.querySelector("#open-import").addEventListener("click", () => { const panel = document.querySelector("#import-panel"); panel.style.display = panel.style.display === "none" ? "block" : "none"; });
    const showReport = (message, report) => { message.innerHTML = importReportHtml(report); message.className = `message show${report.errors.length ? " error" : ""}`; };
    document.querySelector("#upload-form").addEventListener("submit", async event => {
      event.preventDefault(); const message = document.querySelector("#import-message");
      const dry = event.submitter?.dataset.dry === "1";
      try { const result = await api(`/api/materials/upload${dry ? "?dryRun=true" : ""}`, { method: "POST", body: new FormData(event.target) }); showReport(message, result); if (!dry) load(); } catch (error) { showMessage(message, error.message, true); }
    });
    document.querySelector("#paste-form").addEventListener("submit", async event => {
      event.preventDefault(); const message = document.querySelector("#import-message");
      const dry = event.submitter?.dataset.dry === "1";
      try { const content = new FormData(event.target).get("content"); const result = await api(dry ? "/api/questions/validate" : "/api/questions/import", { method: "POST", body: JSON.stringify({ content }) }); showReport(message, result); if (!dry) load(); } catch (error) { showMessage(message, error.message, true); }
    });
  }
  await load();
}

async function examNewPage() {
  if (me.role !== "ADMIN") { location.href = "/exams.html"; return; }
  const [courses, allTopics, tags, students] = await Promise.all([api("/api/courses"), api("/api/topics"), api("/api/tags"), api("/api/students")]);
  // Mỗi đề thuộc đúng một môn: chỉ hiện topic của môn đang chọn.
  let topics = [];
  const courseOptions = courses.map(course => `<option value="${course.id}">${escapeHtml(course.code ? `${course.code} · ${course.name}` : course.name)}</option>`).join("");
  const params = new URLSearchParams(location.search);
  const requestedStrategy = params.get("strategy") || "RANDOM";
  const requestedStudent = params.get("studentId") || "";
  const studentOptions = students.map(student => `<option value="${student.id}" ${String(student.id) === requestedStudent ? "selected" : ""}>${escapeHtml(student.username)} · ${student.attemptCount} lượt làm</option>`).join("");
  document.querySelector("#exam-new").innerHTML = `<form id="generate-form" class="grid sidebar">
    <aside class="panel"><div class="field"><label for="courseId">Môn học</label><select id="courseId" name="courseId">${courseOptions}</select></div><div class="field"><label for="examType">Loại đề</label><select id="examType" name="examType"><option value="MIDTERM">Giữa kỳ</option><option value="FINAL">Cuối kỳ</option><option value="MIXED" selected>Hỗn hợp</option></select></div><div class="field"><label for="count">Số câu</label><input id="count" name="count" type="number" min="1" max="100" value="20"></div><div class="field"><label for="minutes">Thời gian (phút)</label><input id="minutes" name="minutes" type="number" min="1" max="180" value="30"></div><div class="field"><span class="label">Chiến lược</span><div class="segmented">${[["RANDOM","Ngẫu nhiên"],["TOPIC","Theo chương"],["WEAKNESS","Phần yếu"]].map(([value,label]) => `<label><input type="radio" name="strategy" value="${value}" ${value === requestedStrategy ? "checked" : ""}>${label}</label>`).join("")}</div></div>
      <div class="field"><label for="targetStudentId">Giao cho sinh viên</label><select id="targetStudentId" name="targetStudentId"><option value="" id="audience-all">— Tất cả (đề chung) —</option>${studentOptions}</select><small class="muted" id="audience-hint"></small></div>
      <div id="generate-message" class="message"></div><button class="btn" type="submit" style="width:100%">Tạo đề</button></aside>
    <section class="panel"><div id="student-mastery"></div><h2>Phạm vi chủ đề</h2><div class="checks" id="topic-checks"></div><h2 style="margin-top:25px">Tags</h2><div class="checks">${tags.map(tag => `<label class="check"><input type="checkbox" name="tags" value="${escapeHtml(tag.name)}"><span>${escapeHtml(tag.name)} <small class="muted">${tag.type}</small></span></label>`).join("")}</div></section></form>`;
  const studentSelect = document.querySelector("#targetStudentId");
  const strategy = () => document.querySelector('input[name="strategy"]:checked')?.value || "RANDOM";
  // WEAKNESS bắt buộc chọn sinh viên: ẩn lựa chọn "Tất cả".
  const syncAudience = () => {
    const weakness = strategy() === "WEAKNESS";
    const allOption = document.querySelector("#audience-all");
    allOption.disabled = weakness; allOption.hidden = weakness;
    if (weakness && !studentSelect.value && students.length) studentSelect.value = String(students[0].id);
    document.querySelector("#audience-hint").textContent = weakness
      ? "Đề phần yếu chỉ sinh viên này và Admin nhìn thấy."
      : studentSelect.value ? "Đề riêng: chỉ sinh viên này và Admin nhìn thấy." : "Đề chung: mọi sinh viên đều nhìn thấy.";
  };
  // Bảng mastery của sinh viên đang chọn, để Admin thấy vì sao đề nghiêng về các topic yếu.
  const showMastery = async () => {
    const host = document.querySelector("#student-mastery");
    if (!studentSelect.value) { host.innerHTML = ""; return; }
    try {
      const stats = await api(`/api/stats/${studentSelect.value}`);
      const rows = (stats.profile.progress || []).filter(item => item.possible > 0);
      host.innerHTML = `<h2>Mức thành thạo của sinh viên</h2>${rows.length ? rows.map(item => `<div class="progress-row"><span>${escapeHtml(item.topicName)}</span><div class="progress-track"><div class="progress-fill" style="width:${Math.round(item.mastery * 100)}%"></div></div><strong>${Math.round(item.mastery * 100)}%</strong></div>`).join("") : `<div class="empty">Sinh viên chưa có lượt làm bài, không thể tạo đề theo phần yếu.</div>`}<hr style="margin:22px 0;border:0;border-top:1px solid var(--line)">`;
    } catch (error) { host.innerHTML = `<div class="message show error">${escapeHtml(error.message)}</div>`; }
  };
  document.querySelectorAll('input[name="strategy"]').forEach(input => input.addEventListener("change", () => { syncAudience(); showMastery(); }));
  studentSelect.addEventListener("change", () => { syncAudience(); showMastery(); });
  syncAudience(); showMastery();
  const courseSelect = document.querySelector("#courseId");
  // Đánh dấu topic theo loại đề: Giữa kỳ chương 1–7, Cuối kỳ chương 7 trở đi, Hỗn hợp tất cả.
  const applyExamType = () => {
    const type = document.querySelector("#examType").value;
    topics.forEach((topic, index) => { document.querySelectorAll('input[name="topicIds"]')[index].checked = type === "MIXED" || (type === "MIDTERM" ? topic.orderIndex <= 7 : topic.orderIndex >= 7); });
  };
  const renderTopics = () => {
    const courseId = Number(courseSelect.value);
    topics = allTopics.filter(topic => topic.courseId === courseId);
    document.querySelector("#topic-checks").innerHTML = topics.length
      ? topics.map(topic => `<label class="check"><input type="checkbox" name="topicIds" value="${topic.id}" checked><span><strong>${String(topic.orderIndex).padStart(2,"0")}</strong> · ${escapeHtml(topic.name)}</span></label>`).join("")
      : `<div class="empty">Môn này chưa có topic.</div>`;
    applyExamType();
  };
  courseSelect.addEventListener("change", renderTopics);
  document.querySelector("#examType").addEventListener("change", applyExamType);
  renderTopics();
  document.querySelector("#generate-form").addEventListener("submit", async event => {
    event.preventDefault(); const form = new FormData(event.target); const message = document.querySelector("#generate-message");
    const target = form.get("targetStudentId");
    const payload = { courseId: Number(form.get("courseId")), count: Number(form.get("count")), timeLimitSec: Number(form.get("minutes")) * 60, examType: form.get("examType"), strategy: form.get("strategy"), topicIds: form.getAll("topicIds").map(Number), tags: form.getAll("tags"), targetStudentId: target ? Number(target) : null };
    try { const result = await api("/api/exams/generate", { method: "POST", body: JSON.stringify(payload) }); location.href = `/exam-take.html?id=${result.examId}`; } catch (error) { showMessage(message, error.message, true); }
  });
}

async function examTakePage() {
  const examId = new URLSearchParams(location.search).get("id");
  if (!examId) throw new Error("Thiếu mã đề");
  const data = await api(`/api/exams/${examId}`);
  const adminPreview = me.role === "ADMIN";
  const answers = new Map(); let current = 0; let submitting = false;
  // Server ghi giờ bắt đầu và tính hạn chót; tải lại trang thì nhận lại đúng lượt đang làm và đúng hạn chót.
  // Lệch giờ giữa máy và server được bù bằng remainingSec.
  const session = adminPreview ? null : await api(`/api/exams/${examId}/start`, { method: "POST" });
  const deadline = session && session.remainingSec >= 0 ? Date.now() + session.remainingSec * 1000 : 0;
  const host = document.querySelector("#exam-take");
  host.innerHTML = `<header class="page-head"><div><span class="eyebrow">${adminPreview ? "Xem trước · " : ""}${escapeHtml(data.exam.examType)}</span><h1>${escapeHtml(data.exam.title)}</h1></div></header><div class="exam-layout"><aside class="panel exam-sidebar">${adminPreview ? "" : `<div id="timer" class="timer"></div>`}<div class="question-nav" id="question-nav"></div>${adminPreview ? `<a class="btn secondary" href="/exams.html" style="width:100%;margin-top:16px">Về danh sách</a>` : `<button class="btn" id="submit-exam" style="width:100%;margin-top:16px">Nộp bài</button>`}</aside><section id="question"></section></div>`;
  const isDone = question => { const value = answers.get(question.id); return question.qtype === "MCQ" ? Number.isInteger(value) : Array.isArray(value) && value.every(item => typeof item === "boolean"); };
  const renderNav = () => { document.querySelector("#question-nav").innerHTML = data.questions.map((question,index) => `<button class="${index === current ? "current" : ""} ${isDone(question) ? "done" : ""}" data-index="${index}">${index+1}</button>`).join(""); document.querySelectorAll("#question-nav button").forEach(button => button.addEventListener("click", () => { current=Number(button.dataset.index); render(); })); };
  const render = () => {
    const question = data.questions[current]; const value = answers.get(question.id);
    let choices;
    if (question.qtype === "MCQ") choices = question.options.map((option,index) => `<label class="option"><input type="radio" name="answer" value="${index}" ${value === index ? "checked" : ""}><strong>${"ABCD"[index]}.</strong><span>${richText(option)}</span></label>`).join("");
    else { const selected = value || [null,null,null,null]; choices = `<div class="tf-grid"><strong>Mệnh đề</strong><strong class="choice">Đúng</strong><strong class="choice">Sai</strong>${question.statements.map((statement,index) => `<span>${String.fromCharCode(97+index)}. ${richText(statement)}</span><label class="choice"><input type="radio" name="tf-${index}" value="true" ${selected[index] === true ? "checked" : ""}></label><label class="choice"><input type="radio" name="tf-${index}" value="false" ${selected[index] === false ? "checked" : ""}></label>`).join("")}</div>`; }
    document.querySelector("#question").innerHTML = `<article class="question-card"><div style="display:flex;justify-content:space-between"><span class="badge ${question.qtype === "TF" ? "tf" : ""}">${question.qtype}</span><span class="muted">Câu ${current+1} / ${data.questions.length}</span></div><div class="question-content">${richText(question.content)}</div>${choices}<div class="exam-actions"><button class="btn secondary" id="prev" ${current===0?"disabled":""}>← Trước</button><button class="btn" id="next" ${current===data.questions.length-1?"disabled":""}>Tiếp →</button></div></article>`;
    document.querySelectorAll('input[name="answer"]').forEach(input => input.addEventListener("change", () => { answers.set(question.id,Number(input.value));renderNav(); }));
    document.querySelectorAll('input[name^="tf-"]').forEach(input => input.addEventListener("change", () => { const index=Number(input.name.split("-")[1]);const currentValue=answers.get(question.id)||[null,null,null,null];currentValue[index]=input.value==="true";answers.set(question.id,currentValue);renderNav(); }));
    document.querySelector("#prev").addEventListener("click",()=>{if(current>0){current--;render();}});document.querySelector("#next").addEventListener("click",()=>{if(current<data.questions.length-1){current++;render();}});renderNav();
  };
  const submit = async auto => { if(submitting)return;if(!auto&&!confirm(`Nộp bài với ${[...answers.keys()].length}/${data.questions.length} câu đã trả lời?`))return;submitting=true;try{const payload={examId:Number(examId),answers:[...answers.entries()].map(([questionId,selected])=>({questionId,selected}))};const result=await api("/api/attempts",{method:"POST",body:JSON.stringify(payload)});sessionStorage.setItem("smartexam:last-result",JSON.stringify(result));location.href="/result.html";}catch(error){submitting=false;alert(error.message);}};
  if (!adminPreview) {
    document.querySelector("#submit-exam").addEventListener("click",()=>submit(false));
    const updateTimer=()=>{if(!deadline){document.querySelector("#timer").textContent="Không giới hạn";return;}const remaining=Math.max(0,deadline-Date.now());const minutes=Math.floor(remaining/60000),seconds=Math.floor((remaining%60000)/1000);document.querySelector("#timer").textContent=`${String(minutes).padStart(2,"0")}:${String(seconds).padStart(2,"0")}`;if(remaining<=0){clearInterval(timer);submit(true);}};const timer=setInterval(updateTimer,1000);updateTimer();
  }
  render();
}

async function resultPage() {
  const attemptId = new URLSearchParams(location.search).get("attemptId");
  const raw = sessionStorage.getItem("smartexam:last-result");
  if (!attemptId && !raw) { document.querySelector("#result").innerHTML = `<div class="panel empty">Chưa có kết quả trong phiên này.</div>`; return; }
  const data = attemptId ? await api(`/api/attempts/${attemptId}`) : JSON.parse(raw); const percent = data.maxScore ? Math.round(data.attempt.score / data.maxScore * 100) : 0;
  const tutorial = item => {
    const steps = [
      ["Phân tích", item.analysis || "Chưa có nội dung."],
      ["Hint", item.hint || "Chưa có nội dung."],
      ["Suy nghĩ", item.reasoning || (item.explanations || []).filter(Boolean).join("\n") || "Chưa có nội dung."],
      ["Lời giải", item.solution || "Chưa có nội dung."]
    ];
    return `<div class="tutorial" data-tutorial>${steps.map(([title,content],step) => `<section class="tutorial-step"><button class="tutorial-trigger" type="button" data-step="${step}" aria-expanded="false" ${step === 0 ? "" : "disabled"}><span class="tutorial-number">${step + 1}</span><span>${title}</span></button><div class="tutorial-content" hidden><div class="tutorial-text">${richText(content)}</div></div></section>`).join("")}</div>`;
  };
  // Đề thi (answersRevealed = false): chỉ hiện điểm từng câu, không có đáp án và lời giải.
  const revealed = data.answersRevealed !== false;
  const hiddenNote = revealed ? "" : `<div class="panel muted" style="margin-bottom:16px">Đây là đề thi: chỉ hiển thị điểm, đáp án và lời giải được ẩn.</div>`;
  document.querySelector("#result").innerHTML = `<section class="score-band"><div class="score-number">${data.attempt.score.toFixed(2)}</div><div><strong>${percent}% · ${data.maxScore} điểm tối đa</strong><div class="muted">${new Date(data.attempt.submittedAt).toLocaleString("vi-VN")}</div></div></section>${hiddenNote}${data.results.map((item,index) => `<details class="result-item" ${index===0?"open":""}><summary>Câu ${index+1} · ${item.score.toFixed(2)} điểm</summary><div class="result-body"><div class="question-content">${richText(item.content)}</div>${revealed ? tutorial(item) : ""}</div></details>`).join("")}`;
  document.querySelectorAll("[data-tutorial]").forEach(group => {
    const buttons = [...group.querySelectorAll(".tutorial-trigger")];
    buttons.forEach((button, step) => button.addEventListener("click", () => {
      const card = button.closest(".tutorial-step");
      card.classList.add("revealed");
      card.querySelector(".tutorial-content").hidden = false;
      button.setAttribute("aria-expanded", "true");
      if (buttons[step + 1]) buttons[step + 1].disabled = false;
    }));
  });
}

async function start() {
  if (page === "auth") return authPage();
  try { me = await api("/api/me"); } catch (_) { location.href = "/"; return; }
  nav();
  const pages = { dashboard: dashboardPage, courses: coursesPage, bank: bankPage, exams: examsPage, "exam-new": examNewPage, "exam-take": examTakePage, result: resultPage };
  try { await pages[page](); } catch (error) { const main=document.querySelector("main");main.innerHTML=`<div class="panel"><h2>Không thể tải trang</h2><p class="muted">${escapeHtml(error.message)}</p><a class="btn secondary" href="/dashboard.html">Về tổng quan</a></div>`; }
}

start();

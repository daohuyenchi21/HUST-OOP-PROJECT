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

// Gộp báo cáo khi nhập nhiều file cùng lúc: tổng số liệu + chi tiết từng file (mỗi file 1 request riêng).
function multiImportReportHtml(results) {
  const totals = results.reduce((acc, { report }) => ({
    imported: acc.imported + report.imported, updated: acc.updated + report.updated, skipped: acc.skipped + report.skipped,
    errors: acc.errors + report.errors.length, warnings: acc.warnings + report.warnings.length
  }), { imported: 0, updated: 0, skipped: 0, errors: 0, warnings: 0 });
  if (results.length === 1) return importReportHtml(results[0].report);
  const verb = results[0].report.dryRun ? "sẽ nhập" : "đã nhập";
  const head = `<strong>${results.length} file · ${verb} tổng ${totals.imported} câu mới, cập nhật ${totals.updated}, bỏ qua ${totals.skipped}, ${totals.errors} lỗi, ${totals.warnings} cảnh báo.</strong>`;
  const perFile = results.map(({ filename, report }) =>
    `<details ${report.errors.length ? "open" : ""}><summary>${escapeHtml(filename)}: ${report.imported} mới, ${report.updated} cập nhật, ${report.skipped} bỏ qua, ${report.errors.length} lỗi</summary>${importReportHtml(report)}</details>`
  ).join("");
  return head + perFile;
}

// ---- Xem trước khi nhập: từng câu của file (mới / cập nhật / bỏ qua / lỗi), có so sánh trước/sau với câu đang có ----
const PREVIEW_STATUS = { NEW: ["Mới", "pv-new"], UPDATE: ["Cập nhật", "pv-update"], SKIP: ["Bỏ qua", "pv-skip"], ERROR: ["Lỗi", "pv-error"] };

// Các phần khác nhau giữa câu đang có (before) và câu trong file (after): [nhãn, giá trị trước, giá trị sau].
function questionDiff(before, after, beforeTopic, afterTopic) {
  const rows = [];
  const text = value => (value ?? "").toString().trim();
  const add = (label, a, b) => { if (text(a) !== text(b)) rows.push([label, text(a), text(b)]); };
  add("Chủ đề", beforeTopic, afterTopic);
  add("Độ khó", before.difficulty, after.difficulty);
  add("Đề bài", before.content, after.content);
  if (before.qtype !== after.qtype) add("Loại câu", before.qtype, after.qtype);
  if (before.qtype === "MCQ" && after.qtype === "MCQ") {
    add("Đáp án đúng", "ABCD"[before.correctIndex], "ABCD"[after.correctIndex]);
    for (let i = 0; i < 4; i++) add(`Lựa chọn ${"ABCD"[i]}`, before.options[i]?.text, after.options[i]?.text);
  } else if (before.qtype === "TF" && after.qtype === "TF") {
    for (let i = 0; i < 4; i++) {
      add(`Mệnh đề ${"abcd"[i]}`, before.statements[i]?.text, after.statements[i]?.text);
      add(`Đáp án mệnh đề ${"abcd"[i]}`, before.statements[i] ? (before.statements[i].answer ? "Đúng" : "Sai") : "", after.statements[i] ? (after.statements[i].answer ? "Đúng" : "Sai") : "");
    }
  }
  add("Lời giải", before.solution, after.solution);
  add("Gợi ý", before.hint, after.hint);
  add("Phân tích", before.analysis, after.analysis);
  add("Suy nghĩ", before.reasoning, after.reasoning);
  add("Tag", [...(before.tags || [])].sort().join(", "), [...(after.tags || [])].sort().join(", "));
  add("Nguồn", before.source, after.source);
  return rows;
}

function previewBody(item) {
  const issues = list => list.length ? `<ul class="issues">${list.map(issue => `<li><code>${escapeHtml(issue.code)}</code> ${escapeHtml(issue.reason)}</li>`).join("")}</ul>` : "";
  const parts = [];
  if (item.errors.length) parts.push(`<div class="pv-issues pv-issues-error"><strong>Lỗi (câu này sẽ bị bỏ)</strong>${issues(item.errors)}</div>`);
  if (item.warnings.length) parts.push(`<div class="pv-issues"><strong>Cảnh báo</strong>${issues(item.warnings)}</div>`);
  const q = item.question;
  if (!q) {
    parts.push(item.raw
      ? `<div class="muted" style="margin:8px 0 4px">Nội dung gốc của câu trong file:</div><pre class="code"><code>${escapeHtml(item.raw)}</code></pre>`
      : `<div class="muted">Không đọc được nội dung câu này${item.line ? ` (từ dòng ${item.line})` : ""}.</div>`);
    return parts.join("");
  }
  if (item.existing && item.status === "UPDATE") {
    const rows = questionDiff(item.existing, q, item.existingTopicName, item.topicName);
    parts.push(`<div class="pv-diff"><strong>So sánh với câu #${item.existingId} đang có trong ngân hàng</strong>`
      + (rows.length
        ? `<div class="table-wrap"><table><thead><tr><th>Phần thay đổi</th><th>Trước</th><th>Sau</th></tr></thead><tbody>${rows.map(([label, a, b]) =>
          `<tr><td>${escapeHtml(label)}</td><td class="pv-before">${a ? richText(a) : `<span class="muted">(trống)</span>`}</td><td class="pv-after">${b ? richText(b) : `<span class="muted">(trống)</span>`}</td></tr>`).join("")}</tbody></table></div>`
        : `<div class="muted">Không có khác biệt nhìn thấy được.</div>`)
      + `<div class="muted" style="margin-top:6px">Nhập sẽ ghi đè câu #${item.existingId}${item.existing.status === "APPROVED" ? " và đưa về trạng thái chờ duyệt" : ""}.</div></div>`);
  } else if (item.existing && item.status === "SKIP") {
    parts.push(`<div class="pv-issues"><strong>Đã có sẵn:</strong> câu #${item.existingId}${item.existingTopicName ? ` (${escapeHtml(item.existingTopicName)})` : ""} ${item.existing.externalId ? `có ID <code>${escapeHtml(item.existing.externalId)}</code>` : "có cùng nội dung"}; câu trong file không được nhập.</div>`);
  }
  parts.push(`<div class="pv-question"><div class="question-content">${richText(q.content)}</div>${answerList(q)}
    ${q.solution ? `<div class="muted"><strong>Lời giải:</strong> ${richText(q.solution)}</div>` : ""}
    ${q.hint ? `<div class="muted"><strong>Gợi ý:</strong> ${richText(q.hint)}</div>` : ""}
    <div class="tags" style="margin:8px 0">${(q.tags || []).map(tag => `<span class="badge">${escapeHtml(tag)}</span>`).join(" ")}${q.source ? ` <span class="muted">Nguồn: ${escapeHtml(q.source)}</span>` : ""}${q.externalId ? ` <span class="muted">ID: <code>${escapeHtml(q.externalId)}</code></span>` : ""}</div></div>`);
  return parts.join("");
}

function previewRow(item) {
  const [label, css] = PREVIEW_STATUS[item.status] || ["?", "pv-skip"];
  const q = item.question;
  const codes = [...item.errors, ...item.warnings].map(issue => issue.code).filter((code, index, all) => all.indexOf(code) === index);
  const shown = codes.filter(code => code !== "NEW_TAG");
  const summary = q ? previewText(q.content, 300) : (item.raw ? "(không đọc được câu này, xem nội dung gốc)" : "(không đọc được câu này)");
  const search = `${q ? q.content : item.raw || ""} ${q?.externalId || ""} ${item.topicName || ""}`.toLowerCase();
  return `<details class="result-item manage-item preview-item" data-status="${item.status}" data-search="${escapeHtml(search)}">
    <summary class="manage-row preview-row"><span class="mr-status"><span class="pv-badge ${css}">${label}</span></span><span class="mr-num">Câu ${item.block}</span>
      <span class="mr-type">${q ? `<span class="badge ${q.qtype === "TF" ? "tf" : ""}">${q.qtype}</span>` : "—"}</span>
      <span class="mr-diff">${q ? difficultyBadge(q.difficulty) : ""}</span>
      <span class="mr-text" title="${escapeHtml(previewText(q ? q.content : "", 400))}">${escapeHtml(summary)}</span>
      <span class="mr-flags">${shown.slice(0, 2).map(code => `<code>${escapeHtml(code)}</code>`).join(" ")}${shown.length > 2 ? ` +${shown.length - 2}` : ""}</span></summary>
    <div class="result-body">${previewBody(item)}</div></details>`;
}

// Bản xem trước của tất cả file vừa kiểm tra. {filename, report}[] -> HTML.
function importPreviewHtml(results) {
  const files = results.filter(({ report }) => report.preview && report.preview.length);
  if (!files.length) return "";
  const all = files.flatMap(({ report }) => report.preview);
  const count = status => all.filter(item => item.status === status).length;
  const willWrite = count("NEW") + count("UPDATE");
  const chips = [["ALL", "Tất cả", all.length], ["NEW", "Mới", count("NEW")], ["UPDATE", "Cập nhật", count("UPDATE")], ["SKIP", "Bỏ qua", count("SKIP")], ["ERROR", "Lỗi", count("ERROR")]]
    .map(([key, name, n]) => `<button type="button" class="chip${key === "ALL" ? " on" : ""}" data-filter="${key}"${key !== "ALL" && !n ? " disabled" : ""}>${name} <strong>${n}</strong></button>`).join("");
  const perFile = files.map(({ filename, report }) => `<section class="preview-file">${files.length > 1 ? `<h4>${escapeHtml(filename)}</h4>` : ""}
    ${report.previewTotal > report.preview.length ? `<div class="muted">Chỉ hiện ${report.preview.length}/${report.previewTotal} câu đầu của file này.</div>` : ""}
    ${report.preview.map(previewRow).join("")}</section>`).join("");
  return `<section class="panel preview-panel" id="preview-panel">
    <div class="preview-head"><h3 style="margin:0">Xem trước · ${all.length} câu</h3><div class="chips">${chips}</div><input type="search" id="preview-search" placeholder="Tìm trong đề, ID..." autocomplete="off"></div>
    <p class="muted" style="margin:6px 0 12px">Bấm vào một câu để xem đầy đủ. Câu <strong>Cập nhật</strong> có bảng so sánh với bản đang có; câu <strong>Lỗi</strong> sẽ bị bỏ, các câu còn lại vẫn nhập bình thường.</p>
    <div id="preview-list">${perFile}</div>
    <div class="preview-actions"><span class="muted">${willWrite ? `Nhập sẽ thêm <strong>${count("NEW")}</strong> câu mới và cập nhật <strong>${count("UPDATE")}</strong> câu (chưa lưu gì).` : "Không có câu nào để nhập."}</span>
      <button type="button" class="btn" id="preview-import"${willWrite ? "" : " disabled"}>Nhập ${willWrite} câu</button></div></section>`;
}

// Gắn bộ lọc, ô tìm và nút nhập cho bản xem trước vừa dựng. onImport() chạy khi bấm "Nhập".
function bindImportPreview(host, onImport) {
  const panel = host.querySelector("#preview-panel");
  if (!panel) return;
  let filter = "ALL";
  const apply = () => {
    const needle = panel.querySelector("#preview-search").value.trim().toLowerCase();
    panel.querySelectorAll(".preview-item").forEach(row => {
      row.hidden = (filter !== "ALL" && row.dataset.status !== filter) || (needle && !row.dataset.search.includes(needle));
    });
  };
  panel.querySelectorAll(".chip").forEach(chip => chip.addEventListener("click", () => {
    filter = chip.dataset.filter;
    panel.querySelectorAll(".chip").forEach(other => other.classList.toggle("on", other === chip));
    apply();
  }));
  panel.querySelector("#preview-search").addEventListener("input", apply);
  panel.querySelector("#preview-import").addEventListener("click", onImport);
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
  const activeKey = page === "exam-take" && new URLSearchParams(location.search).get("mode") === "review" ? "review" : page;
  const links = [
    ["dashboard", "/dashboard.html", "Tổng quan"],
    ["courses", "/courses.html", "Môn học"],
    ["exams", "/exams.html", "Đề thi"]
  ];
  if (me.role === "ADMIN") links.splice(2, 0, ["bank", "/bank.html", "Ngân hàng"], ["exam-new", "/exam-new.html", "Tạo đề"]);
  else links.push(["review", "/exam-take.html?mode=review", "Cần làm lại"]);
  document.querySelector("#nav").innerHTML = `
    <header class="topbar">
      <a class="brand" href="/dashboard.html">Smart<span>Exam</span></a>
      <nav>${links.map(([key, href, label]) => `<a class="${activeKey === key ? "active" : ""}" href="${href}">${label}</a>`).join("")}</nav>
      <div class="account"><span class="account-name">${escapeHtml(me.username)} · ${me.role === "ADMIN" ? "Admin" : "Sinh viên"}</span><button class="icon-btn" id="logout" title="Đăng xuất" aria-label="Đăng xuất">↪</button></div>
    </header>`;
  document.querySelector("#logout").addEventListener("click", async () => {
    await api("/api/logout", { method: "POST" });
    location.href = "/";
  });
}

function examTable(exams) {
  if (!exams.length) return `<div class="empty">Chưa có đề thi nào được Admin phát hành.</div>`;
  const admin = me.role === "ADMIN";
  // Điểm của lượt nộp gần nhất của chính người xem: x / y và phần trăm.
  const scoreCell = exam => exam.attemptId && exam.score != null
    ? `<strong>${exam.score.toFixed(2)}${exam.maxScore ? ` / ${exam.maxScore}` : ""}</strong>${exam.maxScore ? `<div class="muted">${Math.round(exam.score / exam.maxScore * 100)}%</div>` : ""}`
    : `<span class="muted">—</span>`;
  return `<div class="table-wrap"><table><thead><tr><th>Đề thi</th><th>Số câu</th><th>Thời gian</th>${admin ? "" : "<th>Điểm</th>"}<th>Trạng thái</th><th></th></tr></thead><tbody>${exams.map(exam => {
    const status = admin ? `<span class="badge">Đã phát hành</span>` : exam.attemptId ? `<span class="badge">Đã nộp</span>` : `<span class="badge pending">Chưa làm</span>`;
    const actions = admin
      ? `<a class="btn small secondary" href="/exam-take.html?id=${exam.id}">Xem trước</a><a class="btn small secondary" href="/exam-manage.html?examId=${exam.id}">Quản lý</a>`
      : `${exam.attemptId ? `<a class="btn small secondary" href="/result.html?attemptId=${exam.attemptId}">Xem kết quả</a>` : ""}<a class="btn small" href="/exam-take.html?id=${exam.id}&mode=exam">${exam.attemptId ? "Thi lại" : "Thi"}</a>`;
    return `<tr><td><strong>${escapeHtml(exam.title)}</strong><div class="muted">Tạo ngày ${new Date(exam.createdAt).toLocaleDateString("vi-VN")}</div></td><td>${exam.questionCount}</td><td>${Math.round(exam.timeLimitSec / 60)} phút</td>${admin ? "" : `<td>${scoreCell(exam)}</td>`}<td>${status}</td><td><div style="display:flex;gap:7px;flex-wrap:wrap">${actions}</div></td></tr>`;
  }).join("")}</tbody></table></div>`;
}

// Rút gọn đề bài để xem nhanh: bỏ khối mã, gộp khoảng trắng, cắt bớt.
const previewText = (value, max = 140) => {
  const text = String(value ?? "").replace(/```[^\n]*\n[\s\S]*?\n?```/g, " ‹mã› ").replace(/\s+/g, " ").trim();
  return text.length > max ? text.slice(0, max - 1) + "…" : text;
};

// Câu hỏi -> JSON của trình sửa (cùng định dạng với file nhập).
function editorJson(question, topicNames) {
  const common = { ...(question.externalId ? { id: question.externalId } : {}), ...(question.source ? { source: question.source } : {}), topic: topicNames.get(question.topicId), type: question.qtype, content: question.content, difficulty: question.difficulty, tags: question.tags, analysis: question.analysis, hint: question.hint, reasoning: question.reasoning, solution: question.solution };
  if (question.qtype === "MCQ") return { ...common, options: question.options.map(option => option.text), answer: question.correctIndex, explanations: Object.fromEntries(question.options.map((option, index) => ["ABCD"[index], option.explanation]).filter(([, value]) => value)) };
  return { ...common, statements: question.statements.map(statement => ({ text: statement.text, answer: statement.answer, explanation: statement.explanation })) };
}

// Các lựa chọn của một câu (có đánh dấu đáp án đúng) để xem trong trình quản lý.
function answerList(question) {
  if (question.qtype === "MCQ") return `<ol class="answer-list" type="A">${question.options.map((option, index) => `<li class="${index === question.correctIndex ? "correct" : ""}">${richText(option.text)}${index === question.correctIndex ? " ✓" : ""}</li>`).join("")}</ol>`;
  return `<ol class="answer-list" type="a">${question.statements.map(statement => `<li class="${statement.answer ? "correct" : ""}">${richText(statement.text)} — <strong>${statement.answer ? "Đúng" : "Sai"}</strong></li>`).join("")}</ol>`;
}

async function examManagePage() {
  if (me.role !== "ADMIN") throw new Error("Chỉ Admin được quản lý đề");
  const examId = new URLSearchParams(location.search).get("examId");
  if (!examId) throw new Error("Thiếu mã đề");
  const topicNames = new Map((await api("/api/topics")).map(topic => [topic.id, topic.name]));
  const host = document.querySelector("#manage");
  const render = async () => {
    const { exam, impact, questions } = await api(`/api/exams/${examId}/manage`);
    const present = new Set(questions.map(item => item.question.sourceQuestionId).filter(Boolean));
    host.innerHTML = `
      <section class="panel" style="margin-bottom:18px">
        <div style="display:flex;justify-content:space-between;gap:15px;align-items:center;flex-wrap:wrap">
          <div><h2>${escapeHtml(exam.title)}</h2><div class="muted">${questions.length} câu · ${impact.attempts} lượt làm của ${impact.students} học viên · ${impact.reviewEntries} mục "cần làm lại"</div></div>
          <div style="display:flex;gap:8px;flex-wrap:wrap"><a class="btn small secondary" href="/exam-take.html?id=${exam.id}">Xem trước</a><button class="btn small secondary" id="add-question" type="button">+ Thêm câu từ ngân hàng</button><button class="btn small danger" id="delete-exam" type="button">Xóa đề</button></div>
        </div>
        <p class="muted" style="margin:10px 0 0">Mỗi đề giữ bản sao riêng của câu hỏi: sửa ở đây chỉ ảnh hưởng đề này, kết quả học viên đã nộp được giữ nguyên.</p>
      </section>
      <div id="manage-message" class="message"></div>
      ${questions.map((item, index) => {
        const q = item.question;
        const flags = [item.answered ? `<span class="badge">Đã có lượt làm</span>` : "", !item.hasSource ? `<span class="badge pending">Mất câu nguồn</span>` : item.differsFromSource ? `<span class="badge pending">Khác ngân hàng</span>` : ""].join(" ");
        return `<details class="result-item manage-item"><summary class="manage-row"><span class="mr-num">Câu ${index + 1}</span><span class="mr-type"><span class="badge ${q.qtype === "TF" ? "tf" : ""}">${q.qtype}</span></span><span class="mr-diff">${difficultyBadge(q.difficulty)}</span><span class="mr-text" title="${escapeHtml(previewText(q.content, 400))}">${escapeHtml(previewText(q.content))}</span><span class="mr-flags">${flags}</span></summary><div class="result-body">
          <div class="question-content">${richText(q.content)}</div>${answerList(q)}
          ${q.solution ? `<div class="muted"><strong>Lời giải:</strong> ${richText(q.solution)}</div>` : ""}
          <div class="tags" style="margin:8px 0">${q.tags.map(tag => `<span class="badge">${escapeHtml(tag)}</span>`).join("")}</div>
          <div style="display:flex;gap:7px;flex-wrap:wrap"><button class="btn small secondary" data-act="edit" data-id="${q.id}">Sửa</button><button class="btn small secondary" data-act="sync" data-id="${q.id}" ${item.hasSource && item.differsFromSource ? "" : "disabled"} title="Cập nhật theo câu hiện tại trong ngân hàng">Đồng bộ từ ngân hàng</button><button class="btn small danger" data-act="remove" data-id="${q.id}">Gỡ khỏi đề</button></div>
        </div></details>`;
      }).join("")}
      <dialog id="edit-dialog"><div class="dialog-head"><h2>Sửa câu trong đề</h2><button class="icon-btn" id="close-edit" type="button" title="Đóng">×</button></div><form id="edit-form" class="dialog-body"><div class="field"><label>JSON câu hỏi</label><textarea name="question" style="min-height:420px" required></textarea></div><div id="edit-message" class="message"></div><button class="btn" type="submit">Lưu thay đổi</button></form></dialog>
      <dialog id="add-dialog"><div class="dialog-head"><h2>Thêm câu từ ngân hàng</h2><button class="icon-btn" id="close-add" type="button" title="Đóng">×</button></div><div class="dialog-body"><div class="field"><label>Lọc theo nội dung</label><input id="add-filter" placeholder="Gõ để lọc..."></div><div id="add-list" class="muted">Đang tải...</div></div></dialog>`;
    const byId = new Map(questions.map(item => [item.question.id, item]));
    const message = document.querySelector("#manage-message");
    const guard = async work => { try { await work(); } catch (error) { showMessage(message, error.message, true); window.scrollTo({ top: 0, behavior: "smooth" }); } };
    host.querySelectorAll("[data-act]").forEach(button => button.addEventListener("click", () => guard(async () => {
      const id = Number(button.dataset.id), item = byId.get(id);
      if (button.dataset.act === "edit") {
        const dialog = document.querySelector("#edit-dialog");
        dialog.dataset.id = id;
        dialog.querySelector("textarea").value = JSON.stringify(editorJson(item.question, topicNames), null, 2);
        document.querySelector("#edit-message").className = "message";
        dialog.showModal();
      } else if (button.dataset.act === "sync") {
        if (!confirm("Cập nhật câu này theo bản hiện tại trong ngân hàng?" + (item.answered ? "\nKết quả học viên đã nộp vẫn giữ nguyên." : ""))) return;
        await api(`/api/exams/${examId}/questions/${id}/sync`, { method: "POST" });
        await render();
      } else {
        if (!confirm("Gỡ câu này khỏi đề?" + (item.answered ? "\nKết quả học viên đã nộp vẫn giữ nguyên, nhưng đề mới sẽ không còn câu này." : "") + "\nMục \"cần làm lại\" trỏ vào câu này sẽ bị xóa.")) return;
        await api(`/api/exams/${examId}/questions/${id}`, { method: "DELETE" });
        await render();
      }
    })));
    document.querySelector("#close-edit").addEventListener("click", () => document.querySelector("#edit-dialog").close());
    document.querySelector("#edit-form").addEventListener("submit", async event => {
      event.preventDefault();
      const dialog = document.querySelector("#edit-dialog"), box = document.querySelector("#edit-message");
      try {
        const question = JSON.parse(new FormData(event.target).get("question"));
        await api(`/api/exams/${examId}/questions/${dialog.dataset.id}`, { method: "PUT", body: JSON.stringify({ question }) });
        dialog.close();
        await render();
      } catch (error) { showMessage(box, error.message, true); }
    });
    document.querySelector("#delete-exam").addEventListener("click", () => guard(async () => {
      const text = `Xóa đề "${exam.title}"?\nSẽ mất ${impact.attempts} lượt làm của ${impact.students} học viên và ${impact.reviewEntries} mục "cần làm lại". Không thể hoàn tác.`;
      if (!confirm(text)) return;
      await api(`/api/exams/${examId}`, { method: "DELETE" });
      location.href = "/exams.html";
    }));
    document.querySelector("#close-add").addEventListener("click", () => document.querySelector("#add-dialog").close());
    document.querySelector("#add-question").addEventListener("click", () => guard(async () => {
      const dialog = document.querySelector("#add-dialog"), list = document.querySelector("#add-list"), filter = document.querySelector("#add-filter");
      dialog.showModal();
      const bank = await api("/api/questions?status=APPROVED");
      const paint = () => {
        const needle = filter.value.trim().toLowerCase();
        const shown = bank.filter(q => !needle || q.content.toLowerCase().includes(needle)).slice(0, 60);
        list.innerHTML = shown.length ? shown.map(q => `<div style="display:flex;gap:10px;align-items:center;justify-content:space-between;padding:8px 0;border-bottom:1px solid var(--line)"><div><span class="badge ${q.qtype === "TF" ? "tf" : ""}">${q.qtype}</span> ${difficultyBadge(q.difficulty)} ${escapeHtml(previewText(q.content, 110))}</div><button class="btn small" data-add="${q.id}" ${present.has(q.id) ? "disabled" : ""}>${present.has(q.id) ? "Đã có" : "Thêm"}</button></div>`).join("") + (bank.length > 60 ? `<div class="muted" style="padding-top:8px">Chỉ hiện 60 câu đầu, hãy lọc thêm.</div>` : "") : `<div class="empty">Không có câu phù hợp.</div>`;
        list.querySelectorAll("[data-add]").forEach(button => button.addEventListener("click", () => guard(async () => {
          await api(`/api/exams/${examId}/questions`, { method: "POST", body: JSON.stringify({ questionId: Number(button.dataset.add) }) });
          dialog.close();
          await render();
        })));
      };
      filter.oninput = paint;
      paint();
    }));
  };
  await render();
}

// Hiển thị markdown an toàn (không chèn HTML thô): tiêu đề, đoạn, danh sách, bảng, trích dẫn, khối mã, in đậm/nghiêng, mã nội dòng, liên kết http(s).
function renderMarkdown(source) {
  // Mã nội dòng được tách ra trước (giữ nguyên chữ), định dạng đậm/nghiêng áp dụng cả khi bao quanh mã, rồi đặt mã trở lại.
  const inline = text => {
    const codes = [];
    const masked = text.replace(/`([^`]+)`/g, (match, code) => { codes.push(`<code>${escapeHtml(code)}</code>`); return `\u0001${codes.length - 1}\u0001`; });
    return escapeHtml(masked)
      .replace(/\*\*([^*]+)\*\*/g, "<strong>$1</strong>").replace(/__([^_]+)__/g, "<strong>$1</strong>")
      .replace(/(^|[^*])\*([^*\s][^*]*)\*/g, "$1<em>$2</em>").replace(/(^|[^_\w])_([^_\s][^_]*)_(?![\w])/g, "$1<em>$2</em>")
      .replace(/\[([^\]]+)\]\((https?:\/\/[^\s)]+|\/[^\s)]*|#[^\s)]*)\)/g, (match, label, url) => `<a href="${url}" target="_blank" rel="noopener noreferrer">${label}</a>`)
      .replace(/\u0001(\d+)\u0001/g, (match, index) => codes[Number(index)]);
  };
  const lines = String(source ?? "").replace(/\r\n?/g, "\n").split("\n");
  const isTableSep = line => /^\s*\|?\s*:?-{2,}:?\s*(\|\s*:?-{2,}:?\s*)*\|?\s*$/.test(line || "");
  const cells = line => line.trim().replace(/^\|/, "").replace(/\|$/, "").split("|").map(cell => cell.trim());
  const startsBlock = line => /^(#{1,6}\s|```|>|\s*[-*+]\s+|\s*\d+[.)]\s+)/.test(line) || /^(-{3,}|\*{3,}|_{3,})\s*$/.test(line);
  const out = [];
  let i = 0;
  while (i < lines.length) {
    const line = lines[i];
    if (/^```/.test(line)) {
      const code = []; i++;
      while (i < lines.length && !/^```/.test(lines[i])) code.push(lines[i++]);
      i++;
      out.push(`<pre class="code"><code>${escapeHtml(code.join("\n"))}</code></pre>`);
      continue;
    }
    if (!line.trim()) { i++; continue; }
    let match;
    if ((match = line.match(/^(#{1,6})\s+(.*)$/))) { const level = Math.min(match[1].length + 2, 6); out.push(`<h${level}>${inline(match[2].trim())}</h${level}>`); i++; continue; }
    if (/^(-{3,}|\*{3,}|_{3,})\s*$/.test(line)) { out.push("<hr>"); i++; continue; }
    if (/^>/.test(line)) {
      const quote = [];
      while (i < lines.length && /^>/.test(lines[i])) quote.push(lines[i++].replace(/^>\s?/, ""));
      out.push(`<blockquote>${quote.map(inline).join("<br>")}</blockquote>`);
      continue;
    }
    if (/^\s*[-*+]\s+/.test(line)) {
      const items = [];
      while (i < lines.length && /^\s*[-*+]\s+/.test(lines[i])) items.push(lines[i++].replace(/^\s*[-*+]\s+/, ""));
      out.push(`<ul>${items.map(item => `<li>${inline(item)}</li>`).join("")}</ul>`);
      continue;
    }
    if (/^\s*\d+[.)]\s+/.test(line)) {
      const items = [];
      while (i < lines.length && /^\s*\d+[.)]\s+/.test(lines[i])) items.push(lines[i++].replace(/^\s*\d+[.)]\s+/, ""));
      out.push(`<ol>${items.map(item => `<li>${inline(item)}</li>`).join("")}</ol>`);
      continue;
    }
    if (line.includes("|") && isTableSep(lines[i + 1])) {
      const head = cells(line); i += 2;
      const rows = [];
      while (i < lines.length && lines[i].trim() && lines[i].includes("|")) rows.push(cells(lines[i++]));
      out.push(`<div class="table-wrap"><table><thead><tr>${head.map(cell => `<th>${inline(cell)}</th>`).join("")}</tr></thead><tbody>${rows.map(row => `<tr>${row.map(cell => `<td>${inline(cell)}</td>`).join("")}</tr>`).join("")}</tbody></table></div>`);
      continue;
    }
    const paragraph = [];
    while (i < lines.length && lines[i].trim() && !startsBlock(lines[i]) && !(lines[i].includes("|") && isTableSep(lines[i + 1]))) paragraph.push(lines[i++].trim());
    if (!paragraph.length) { paragraph.push(lines[i++].trim()); }
    out.push(`<p>${inline(paragraph.join(" "))}</p>`);
  }
  return out.join("\n");
}

// Mở hộp xem tóm tắt lý thuyết của một chương (dựng hộp thoại khi cần, dùng được ở mọi trang).
async function openSummary(topicId, name) {
  let dialog = document.querySelector("#summary-dialog");
  if (!dialog) {
    document.body.insertAdjacentHTML("beforeend", `<dialog id="summary-dialog" class="wide"><div class="dialog-head"><h2 id="summary-title"></h2><button class="icon-btn" id="close-summary" type="button" title="Đóng">×</button></div><div class="dialog-body md" id="summary-body"></div></dialog>`);
    dialog = document.querySelector("#summary-dialog");
    document.querySelector("#close-summary").addEventListener("click", () => dialog.close());
  }
  document.querySelector("#summary-title").textContent = `Tóm tắt lý thuyết · ${name}`;
  const body = document.querySelector("#summary-body");
  body.textContent = "Đang tải...";
  dialog.showModal();
  try {
    const data = await api(`/api/topics/${topicId}/summary`);
    body.innerHTML = data.markdown ? renderMarkdown(data.markdown) : `<div class="empty">Chương này chưa có tóm tắt.</div>`;
  } catch (error) { body.textContent = error.message; }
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

// Tổng quan: Admin giữ giao diện cũ; học viên xem tiến độ theo môn → chủ đề → tag.
async function dashboardPage() {
  if (me.role === "ADMIN") return adminDashboardPage();
  return studentDashboardPage();
}

const percent = value => value == null ? "—" : `${Math.round(value * 100)}%`;
const masteryBar = value => `<div class="progress-track"><div class="progress-fill ${value == null ? "" : value < 0.5 ? "low" : value < 0.8 ? "mid" : "high"}" style="width:${value == null ? 0 : Math.round(value * 100)}%"></div></div>`;

function courseProgressHtml(data, exams) {
  const course = data.course;
  const coverage = data.approved ? Math.round(data.answered / data.approved * 100) : 0;
  const weakTopics = data.weakestTopics, weakTags = data.weakestTags;
  const topicRow = topic => `<details class="topic-item">
    <summary class="topic-line"><span class="tl-name"><strong>${String(topic.orderIndex).padStart(2, "0")}</strong> · ${escapeHtml(topic.name)}</span>
      <span class="tl-cover muted">${topic.answered}/${topic.approved} câu</span>
      <span class="tl-bar">${masteryBar(topic.mastery)}</span><strong class="tl-pct">${topic.mastery == null ? `<span class="muted">chưa làm</span>` : percent(topic.mastery)}</strong></summary>
    <div class="topic-body">
      ${topic.tags.length ? `<div class="muted" style="font-size:12px;font-weight:700;margin-bottom:6px">Tag trong chủ đề này</div>
        <div class="tag-lines">${[...topic.tags].sort((a, b) => (b.answered > 0) - (a.answered > 0) || a.name.localeCompare(b.name)).map(tag => `<div class="tag-line"><span><span class="badge ${tag.type === "EXAM" ? "tf" : ""}">${escapeHtml(tag.name)}</span></span><span class="tl-cover muted">${tag.answered}/${tag.approved} câu</span><span class="tl-bar">${masteryBar(tag.mastery)}</span><strong class="tl-pct">${tag.mastery == null ? `<span class="muted">—</span>` : percent(tag.mastery)}</strong></div>`).join("")}</div>`
        : `<div class="muted">Chủ đề này chưa có tag.</div>`}
      ${topic.hasSummary ? `<div style="margin-top:10px"><button class="btn small secondary summary-open" type="button" data-id="${topic.id}" data-name="${escapeHtml(topic.name)}">Ôn lý thuyết</button></div>` : ""}
    </div></details>`;
  const history = data.history.map(item => `<a href="/result.html?attemptId=${item.id}" class="history-line"><span>${new Date(item.submittedAt).toLocaleDateString("vi-VN")}${item.kind === "REVIEW" ? " · làm lại" : ""}</span><strong>${item.score.toFixed(2)}${item.maxScore ? ` / ${item.maxScore}` : ""} điểm</strong></a>`).join("");
  return `
    <section class="grid three" style="margin-bottom:18px">
      <div class="metric"><small>Đã gặp / câu đã duyệt</small><strong>${data.answered}/${data.approved}</strong><div class="muted" style="margin-top:6px">${coverage}% ngân hàng của môn</div></div>
      <div class="metric"><small>Điểm trung bình các đề thi</small><strong>${data.averagePercent == null ? "—" : `${Math.round(data.averagePercent)}%`}</strong><div class="muted" style="margin-top:6px">${data.examAttempts} lượt thi</div></div>
      <div class="metric"><small>Câu cần làm lại</small><strong>${data.reviewCount}</strong><div style="margin-top:6px">${data.reviewCount ? `<a href="/exam-take.html?mode=review&courseId=${course.id}">Làm lại ngay →</a>` : `<span class="muted">Không còn câu nào</span>`}</div></div>
    </section>
    <section class="grid dash-grid">
      <div class="panel"><h2>Chủ đề</h2><p class="muted" style="margin:0 0 10px;font-size:13px">Thành thạo tính theo lần trả lời gần nhất của từng câu. Bấm một chủ đề để xem tag.</p>
        <div class="topic-lines">${data.topics.map(topicRow).join("")}</div></div>
      <div class="panel"><h2>Ưu tiên tiếp theo</h2>
        ${weakTopics.length || weakTags.length ? `
          ${weakTopics.length ? `<div class="muted" style="font-size:12px;font-weight:700">Chủ đề yếu nhất</div>${weakTopics.map(item => `<div class="weak-line"><strong>${escapeHtml(item.name)}</strong><span>${percent(item.mastery)} <small class="muted">(${item.answered} câu)</small></span></div>`).join("")}` : ""}
          ${weakTags.length ? `<div class="muted" style="font-size:12px;font-weight:700;margin-top:12px">Tag yếu nhất</div>${weakTags.map(item => `<div class="weak-line"><span class="badge ${item.type === "EXAM" ? "tf" : ""}">${escapeHtml(item.name)}</span><span>${percent(item.mastery)} <small class="muted">(${item.answered} câu)</small></span></div>`).join("")}` : ""}`
          : `<div class="empty">Chưa đủ dữ liệu: cần đã gặp ít nhất 3 câu trong một chủ đề hoặc tag.</div>`}
        <h3 style="margin-top:28px">Lịch sử gần đây</h3>${history || `<div class="empty">Chưa có lượt nộp ở môn này.</div>`}</div>
    </section>
    <section class="panel" style="margin-top:18px"><div style="display:flex;justify-content:space-between;gap:16px;align-items:center;margin-bottom:14px"><h2 style="margin:0">Đề thi gần đây của ${escapeHtml(course.code)}</h2><a class="btn small secondary" href="/exams.html">Xem tất cả</a></div>
      ${examTable(exams.filter(exam => exam.courseId === course.id).slice(0, 5))}</section>`;
}

async function studentDashboardPage() {
  const [overview, exams] = await Promise.all([api(`/api/progress/${me.id}`), api("/api/exams")]);
  const host = document.querySelector("#dashboard");
  if (!overview.length) { host.innerHTML = `<div class="panel empty">Chưa có môn học nào.</div>`; return; }
  const remembered = Number(localStorage.getItem("smartexam:dash-course"));
  let current = (overview.find(course => course.id === remembered) || overview[0]).id;
  const render = async () => {
    const tabs = `<div class="course-tabs" role="tablist">${overview.map(course => `<button type="button" role="tab" class="course-tab${course.id === current ? " on" : ""}" data-course="${course.id}" aria-selected="${course.id === current}"><strong>${escapeHtml(course.code)}</strong><small>${escapeHtml(course.name.replace(/^.*? [–-] /, ""))}</small><span class="muted">đã gặp ${course.answered}/${course.approved} · ${course.mastery == null ? "chưa làm" : `thành thạo ${percent(course.mastery)}`}</span></button>`).join("")}</div>`;
    host.innerHTML = `${tabs}<div id="course-progress"><div class="muted">Đang tải...</div></div>`;
    host.querySelectorAll(".course-tab").forEach(button => button.addEventListener("click", () => { current = Number(button.dataset.course); localStorage.setItem("smartexam:dash-course", String(current)); render(); }));
    try {
      const data = await api(`/api/progress/${me.id}/courses/${current}`);
      const target = document.querySelector("#course-progress");
      target.innerHTML = courseProgressHtml(data, exams);
      target.querySelectorAll(".summary-open").forEach(button => button.addEventListener("click", () => openSummary(Number(button.dataset.id), button.dataset.name)));
    } catch (error) { document.querySelector("#course-progress").innerHTML = `<div class="panel empty">${escapeHtml(error.message)}</div>`; }
  };
  await render();
}

async function adminDashboardPage() {
  const [data, exams] = await Promise.all([api(`/api/stats/${me.id}`), api("/api/exams")]);
  const primary = document.querySelector("#dashboard-primary");
  if (me.role === "ADMIN") { primary.href = "/exam-new.html"; primary.textContent = "+ Tạo đề mới"; }
  const progress = data.profile.progress || [];
  const attempted = data.attempts.length;
  const examAttempts = data.attempts.filter(item => item.kind !== "REVIEW" && item.maxScore > 0);
  const average = examAttempts.length ? examAttempts.reduce((sum, item) => sum + item.score / item.maxScore, 0) / examAttempts.length * 100 : 0;
  const weakest = data.weakest[0];
  const nextAction = me.role === "ADMIN" ? `<a class="btn" href="/exam-new.html?strategy=WEAKNESS">Tạo đề theo phần yếu</a>` : `<a class="btn" href="/exams.html">Chọn đề để thi</a>`;
  document.querySelector("#dashboard").innerHTML = `
    <section class="grid three" style="margin-bottom:18px">
      <div class="metric"><small>Câu đã duyệt</small><strong>${data.approvedQuestions}</strong></div>
      <div class="metric"><small>Lượt làm bài</small><strong>${attempted}</strong></div>
      <div class="metric"><small>Điểm trung bình các đề thi</small><strong>${average.toFixed(0)}%</strong></div>
    </section>
    <section class="grid two">
      <div class="panel"><h2>Mức độ thành thạo</h2>${progress.map(item => `
        <div class="progress-row"><span>${escapeHtml(item.topicName)}</span><div class="progress-track"><div class="progress-fill" style="width:${Math.round(item.mastery * 100)}%"></div></div><strong>${Math.round(item.mastery * 100)}%</strong></div>`).join("")}</div>
      <div class="panel"><h2>Ưu tiên tiếp theo</h2>${weakest ? `<p><strong>${escapeHtml(weakest.topicName)}</strong></p><p class="muted">Mức hiện tại ${Math.round(weakest.mastery * 100)}%</p>${nextAction}` : `<div class="empty">Chưa có dữ liệu làm bài.</div>`}
        <h3 style="margin-top:28px">Lịch sử gần đây</h3>${data.attempts.slice(0, 5).map(item => `<a href="/result.html?attemptId=${item.id}" style="display:flex;justify-content:space-between;padding:9px 0;border-bottom:1px solid var(--line)"><span>${new Date(item.submittedAt).toLocaleDateString("vi-VN")}${item.kind === "REVIEW" ? " · làm lại" : ""}</span><strong>${item.score.toFixed(2)}${item.maxScore ? ` / ${item.maxScore}` : ""} điểm</strong></a>`).join("") || `<div class="empty">Chưa có lượt nộp.</div>`}</div>
    </section>
    <section class="panel" style="margin-top:18px"><div style="display:flex;justify-content:space-between;gap:16px;align-items:center;margin-bottom:14px"><h2 style="margin:0">Đề thi gần đây</h2><a class="btn small secondary" href="/exams.html">Xem tất cả</a></div>
      ${examTable(exams.slice(0, 5))}
    </section>
    <section class="panel" style="margin-top:18px"><h2>Thành thạo theo tag</h2><div class="grid three">${data.tagProgress.map(item => `<div><div style="display:flex;justify-content:space-between"><strong>${escapeHtml(item.tagName)}</strong><span>${Math.round(item.mastery*100)}%</span></div><div class="progress-track" style="margin-top:8px"><div class="progress-fill" style="width:${Math.round(item.mastery*100)}%"></div></div></div>`).join("")}</div></section>`;
}

async function examsPage() {
  const [exams, courses] = await Promise.all([api("/api/exams"), api("/api/courses")]);
  if (me.role !== "ADMIN") document.querySelector("#exam-create").remove();
  // Đề thi nhóm theo môn; đề chưa biết môn (đề cũ rỗng) nằm cuối.
  const groups = courses.map(course => ({ title: course.code + " · " + course.name, items: exams.filter(exam => exam.courseId === course.id) }));
  const orphans = exams.filter(exam => !courses.some(course => course.id === exam.courseId));
  if (orphans.length) groups.push({ title: "Chưa rõ môn", items: orphans });
  const shown = groups.filter(group => group.items.length);
  const heading = group => shown.length > 1 || courses.length > 1 ? '<h2 style="margin-top:0">' + escapeHtml(group.title) + ' <small class="muted">' + group.items.length + ' đề</small></h2>' : "";
  document.querySelector("#exams").innerHTML = !shown.length ? '<section class="panel">' + examTable([]) + '</section>'
    : shown.map(group => '<section class="panel" style="margin-bottom:18px">' + heading(group) + examTable(group.items) + '</section>').join("");
}

async function coursesPage() {
  const [courses, topics, tags] = await Promise.all([api("/api/courses"), api("/api/topics"), api("/api/tags")]);
  const admin = me.role === "ADMIN" ? `<section class="panel" style="margin-bottom:18px"><h2>Quản trị danh mục</h2><div class="grid three"><form id="course-create"><div class="field"><label>Mã môn (dùng cho #COURSE)</label><input name="code" placeholder="IT3100" pattern="[A-Za-z0-9_-]{1,20}"></div><div class="field"><label>Tên môn</label><input name="name" required></div><button class="btn small">+ Môn học</button></form><form id="topic-create"><div class="field"><label>Môn học</label><select name="courseId">${courses.map(c=>`<option value="${c.id}">${escapeHtml(c.name)}</option>`).join("")}</select></div><div class="field"><label>Mã topic</label><input name="name" required></div><div class="field"><label>Thứ tự</label><input name="orderIndex" type="number" min="0" required></div><button class="btn small">+ Topic</button></form><form id="tag-create"><div class="field"><label>Tên tag</label><input name="name" required></div><div class="field"><label>Loại</label><select name="type"><option>SKILL</option><option>EXAM</option></select></div><button class="btn small">+ Tag</button></form></div><h3 style="margin-top:22px">Tags</h3><div class="tags">${tags.map(tag=>`<span class="badge">${escapeHtml(tag.name)} <button class="tag-delete" data-id="${tag.id}" title="Xóa" style="border:0;background:transparent;cursor:pointer">×</button></span>`).join("")}</div></section>` : "";
  document.querySelector("#courses").innerHTML = admin + courses.map(course => `
    <section class="panel" style="margin-bottom:18px"><div style="display:flex;justify-content:space-between;gap:15px;align-items:center"><div><span class="badge">Đang mở</span><h2 style="margin-top:8px">${escapeHtml(course.name)}</h2><div class="muted">Mã môn: <code>${escapeHtml(course.code)}</code></div></div><div style="display:flex;gap:7px;align-items:center"><strong>${topics.filter(t => t.courseId === course.id).length} chủ đề</strong>${me.role === "ADMIN" ? `<button class="btn small secondary course-edit" data-id="${course.id}">Sửa</button><button class="btn small danger course-delete" data-id="${course.id}">×</button>` : ""}</div></div>
    <div class="table-wrap"><table><thead><tr><th>Thứ tự</th><th>Mã chủ đề</th><th>Lý thuyết</th>${me.role === "ADMIN" ? "<th></th>" : ""}</tr></thead><tbody>${topics.filter(t => t.courseId === course.id).map(topic => `<tr><td>${String(topic.orderIndex).padStart(2, "0")}</td><td><strong>${escapeHtml(topic.name)}</strong></td><td>${topic.hasSummary ? `<button class="btn small secondary summary-open" data-id="${topic.id}" data-name="${escapeHtml(topic.name)}">Xem tóm tắt</button>` : `<span class="muted">Chưa có</span>`}</td>${me.role === "ADMIN" ? `<td><label class="btn small secondary" style="cursor:pointer" title="Tải file .md làm tóm tắt lý thuyết của chương">${topic.hasSummary ? "Thay file .md" : "Tải file .md"}<input type="file" class="summary-file" data-id="${topic.id}" accept=".md,.markdown,.txt,text/markdown,text/plain" hidden></label>${topic.hasSummary ? ` <button class="btn small danger summary-clear" data-id="${topic.id}" title="Xóa tóm tắt">Xóa tóm tắt</button>` : ""} <button class="btn small secondary topic-edit" data-id="${topic.id}">Sửa</button> <button class="btn small danger topic-delete" data-id="${topic.id}">×</button></td>` : ""}</tr>`).join("")}</tbody></table></div></section>`).join("");
  document.querySelectorAll(".summary-open").forEach(button => button.addEventListener("click", () => openSummary(Number(button.dataset.id), button.dataset.name)));
  if (me.role === "ADMIN") {
    document.querySelectorAll(".summary-file").forEach(input => input.addEventListener("change", async () => {
      const file = input.files[0];
      if (!file) return;
      try {
        const markdown = await file.text();
        if (!markdown.trim()) throw new Error("File rỗng");
        const topic = topics.find(t => t.id === Number(input.dataset.id));
        if (topic.hasSummary && !confirm(`Thay tóm tắt hiện có của ${topic.name} bằng file "${file.name}"?`)) { input.value = ""; return; }
        await api(`/api/topics/${topic.id}/summary`, { method: "PUT", body: JSON.stringify({ markdown }) });
        coursesPage();
      } catch (error) { alert(error.message); input.value = ""; }
    }));
    document.querySelectorAll(".summary-clear").forEach(button => button.addEventListener("click", async () => { if (confirm("Xóa tóm tắt lý thuyết của chương này?")) { await api(`/api/topics/${button.dataset.id}/summary`, { method: "DELETE" }); coursesPage(); } }));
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

const difficultyBand = value => value <= 3 ? ["easy", "dễ"] : value <= 5 ? ["mid", "vừa"] : ["hard", "khó"];
const difficultyBadge = value => { const [band, label] = difficultyBand(value); return `<span class="diff diff-${band}" title="Độ khó ${value}/10 (${label})">Độ khó ${value}/10 · ${label}</span>`; };

async function bankPage() {
  const host = document.querySelector("#bank");
  let loadedQuestions = [];
  let bulkNote = "";
  if (me.role !== "ADMIN") document.querySelector("#open-import").style.display = "none";
  const [topics, tags] = await Promise.all([api("/api/topics"), api("/api/tags")]);
  host.innerHTML = `
    <section class="panel" style="margin-bottom:18px"><form id="filters" class="grid three">
      <div class="field" style="margin:0"><label>Chủ đề</label><select name="topicId"><option value="">Tất cả</option>${topics.map(t => `<option value="${t.id}">${escapeHtml(t.name)}</option>`).join("")}</select></div>
      <div class="field" style="margin:0"><label>Trạng thái</label><select name="status"><option value="">Tất cả</option><option value="APPROVED">Đã duyệt</option><option value="PENDING">Chờ duyệt</option></select></div>
      <div class="field" style="margin:0"><label>Dạng câu</label><select name="qtype"><option value="">Tất cả</option><option value="MCQ">MCQ</option><option value="TF">Đúng / Sai</option></select></div>
      <div class="field" style="margin:0"><label>Độ khó từ (1-10)</label><input name="dmin" type="number" min="1" max="10" placeholder="1"></div>
      <div class="field" style="margin:0"><label>Độ khó đến (1-10)</label><input name="dmax" type="number" min="1" max="10" placeholder="10"></div>
    </form></section>
    <section id="import-panel" class="panel" style="display:none;margin-bottom:18px"><h2>Nhập TXT / JSON</h2><div class="grid two"><form id="upload-form"><div class="field"><label>Chọn file (có thể chọn nhiều file cùng lúc)</label><input name="file" type="file" accept=".txt,.json" multiple required></div><div style="display:flex;gap:8px;flex-wrap:wrap"><button class="btn secondary" type="submit" data-dry="1">Kiểm tra trước (không lưu)</button><button class="btn" type="submit">Tải lên và nhập</button></div></form><form id="paste-form"><div class="field"><label>Nội dung chuẩn</label><textarea name="content" required></textarea></div><div style="display:flex;gap:8px;flex-wrap:wrap"><button class="btn secondary" type="submit" data-dry="1">Kiểm tra trước (không lưu)</button><button class="btn" type="submit">Nhập nội dung</button></div></form></div><div id="import-message" class="message"></div><div id="import-preview"></div></section>
    <section class="panel"><div id="question-list"></div></section>
    <dialog id="edit-dialog"><div class="dialog-head"><h2>Sửa câu hỏi</h2><button class="icon-btn" id="close-edit" type="button" title="Đóng">×</button></div><form id="edit-form" class="dialog-body"><div class="field"><label>JSON câu hỏi</label><textarea name="question" style="min-height:420px" required></textarea></div><div id="edit-message" class="message"></div><button class="btn" type="submit">Lưu thay đổi</button></form></dialog>
    <dialog id="copies-dialog"><div class="dialog-head"><h2>Đề đang dùng câu này</h2><button class="icon-btn" id="close-copies" type="button" title="Đóng">×</button></div><div class="dialog-body" id="copies-body">Đang tải...</div></dialog>`;
  const topicNames = new Map(topics.map(topic => [topic.id, topic.name]));
  const canonical = question => {
    const common = { ...(question.externalId ? { id: question.externalId } : {}), ...(question.source ? { source: question.source } : {}), topic: topicNames.get(question.topicId), type: question.qtype, content: question.content, difficulty: question.difficulty, tags: question.tags, analysis: question.analysis, hint: question.hint, reasoning: question.reasoning, solution: question.solution };
    if (question.qtype === "MCQ") return { ...common, options: question.options.map(option => option.text), answer: question.correctIndex, explanations: Object.fromEntries(question.options.map((option,index) => ["ABCD"[index], option.explanation]).filter(([,value]) => value)) };
    return { ...common, statements: question.statements.map(statement => ({ text: statement.text, answer: statement.answer, explanation: statement.explanation })) };
  };
  const openCopies = async id => {
    const dialog = document.querySelector("#copies-dialog"), body = document.querySelector("#copies-body");
    body.textContent = "Đang tải..."; dialog.showModal();
    try {
      const copies = await api(`/api/questions/${id}/copies`);
      if (!copies.length) { body.innerHTML = `<div class="empty">Chưa có đề nào dùng bản sao của câu này.</div>`; return; }
      body.innerHTML = `<p class="muted">Mỗi đề giữ bản sao riêng. Chọn các đề muốn cập nhật theo nội dung hiện tại của câu trong ngân hàng (kết quả học viên đã nộp giữ nguyên).</p>${copies.map(copy => `<label style="display:flex;gap:10px;align-items:center;padding:8px 0;border-bottom:1px solid var(--line)"><input type="checkbox" class="copy-check" data-exam="${copy.examId}" ${copy.differs ? "checked" : ""}><span><a href="/exam-manage.html?examId=${copy.examId}">${escapeHtml(copy.examTitle)}</a> ${copy.differs ? `<span class="badge pending">Khác ngân hàng</span>` : `<span class="badge">Giống ngân hàng</span>`} ${copy.answered ? `<span class="badge">Đã có lượt làm</span>` : ""}</span></label>`).join("")}<div id="copies-message" class="message"></div><button class="btn" id="copies-sync" type="button" style="margin-top:12px">Đồng bộ các đề đã chọn</button>`;
      document.querySelector("#copies-sync").addEventListener("click", async () => {
        const examIds = [...body.querySelectorAll(".copy-check")].filter(box => box.checked).map(box => Number(box.dataset.exam));
        const message = document.querySelector("#copies-message");
        if (!examIds.length) { showMessage(message, "Chưa chọn đề nào.", true); return; }
        try { const result = await api(`/api/questions/${id}/sync`, { method: "POST", body: JSON.stringify({ examIds }) }); showMessage(message, `Đã đồng bộ ${result.synced} đề.`); }
        catch (error) { showMessage(message, error.message, true); }
      });
    } catch (error) { body.textContent = error.message; }
  };
  const load = async () => {
    const query = new URLSearchParams(new FormData(document.querySelector("#filters")));
    const dmin = Number(query.get("dmin")) || 1, dmax = Number(query.get("dmax")) || 10;
    query.delete("dmin"); query.delete("dmax");
    [...query.entries()].forEach(([key, value]) => { if (!value) query.delete(key); });
    const questions = (await api(`/api/questions?${query}`)).filter(question => question.difficulty >= dmin && question.difficulty <= dmax); loadedQuestions = questions;
    const admin = me.role === "ADMIN";
    const pendingShown = questions.filter(question => question.status === "PENDING").length;
    const bulkBar = admin ? `<div class="bulk-bar"><span id="bulk-info" class="muted"></span><button class="btn small secondary" type="button" id="bulk-all">Chọn tất cả (${questions.length})</button><button class="btn small secondary" type="button" id="bulk-pending"${pendingShown ? "" : " disabled"}>Chọn câu chờ duyệt (${pendingShown})</button><button class="btn small secondary" type="button" id="bulk-none">Bỏ chọn</button><button class="btn small" type="button" id="bulk-approve" disabled>Duyệt 0 câu chờ duyệt</button><button class="btn small danger" type="button" id="bulk-delete" disabled>Xóa 0 câu đã chọn</button>${bulkNote ? `<span class="bulk-note">${escapeHtml(bulkNote)}</span>` : ""}</div>` : "";
    const row = question => `<tr>${admin ? `<td><input type="checkbox" class="row-check" data-id="${question.id}" data-status="${question.status}" aria-label="Chọn câu #${question.id}"></td>` : ""}<td>#${question.id}${question.externalId ? `<div class="muted">${escapeHtml(question.externalId)}</div>` : ""}</td><td><details class="q-fold"><summary><strong>${escapeHtml(previewText(question.content, 150))}</strong><div class="muted">${difficultyBadge(question.difficulty)}${question.source ? ` · ${escapeHtml(question.source)}` : ""}</div></summary><div class="q-detail"><div class="question-content">${richText(question.content)}</div>${answerList(question)}${question.solution ? `<div class="muted"><strong>Lời giải:</strong> ${richText(question.solution)}</div>` : ""}</div></details></td><td><span class="badge ${question.qtype === "TF" ? "tf" : ""}">${question.qtype}</span></td><td><div class="tags">${question.tags.map(tag => `<span class="badge">${escapeHtml(tag)}</span>`).join("")}</div></td><td><span class="badge ${question.status === "PENDING" ? "pending" : ""}">${question.status}</span></td>${admin ? `<td><div style="display:flex;gap:6px;flex-wrap:wrap">${question.status === "PENDING" ? `<button class="btn small approve" data-id="${question.id}">Duyệt</button>` : ""}<button class="btn small secondary edit" data-id="${question.id}">Sửa</button><button class="btn small secondary copies" data-id="${question.id}" title="Các đề đang dùng bản sao của câu này">Đề dùng</button><button class="btn small danger remove" data-id="${question.id}" title="Xóa">×</button></div></td>` : ""}</tr>`;
    document.querySelector("#question-list").innerHTML = questions.length ? `${bulkBar}<div class="table-wrap"><table><thead><tr>${admin ? `<th style="width:34px"><input type="checkbox" id="select-all" title="Chọn / bỏ chọn tất cả câu đang hiển thị"></th>` : ""}<th>ID</th><th>Câu hỏi</th><th>Dạng</th><th>Tags</th><th>Trạng thái</th>${admin ? "<th></th>" : ""}</tr></thead><tbody>${questions.map(row).join("")}</tbody></table></div>` : `<div class="empty">Không có câu hỏi phù hợp.</div>`;
    bulkNote = "";
    if (admin && questions.length) {
      const rows = [...document.querySelectorAll(".row-check")], all = document.querySelector("#select-all");
      const approveButton = document.querySelector("#bulk-approve"), deleteButton = document.querySelector("#bulk-delete");
      const picked = () => rows.filter(box => box.checked);
      const refreshBulk = () => {
        const chosen = picked(), pending = chosen.filter(box => box.dataset.status === "PENDING").length;
        document.querySelector("#bulk-info").textContent = `Đã chọn ${chosen.length}/${rows.length} câu` + (chosen.length ? ` (${pending} chờ duyệt, ${chosen.length - pending} đã duyệt)` : "");
        approveButton.disabled = pending === 0; approveButton.textContent = `Duyệt ${pending} câu chờ duyệt`;
        deleteButton.disabled = chosen.length === 0; deleteButton.textContent = `Xóa ${chosen.length} câu đã chọn`;
        all.checked = chosen.length > 0 && chosen.length === rows.length; all.indeterminate = chosen.length > 0 && chosen.length < rows.length;
      };
      rows.forEach(box => box.addEventListener("change", refreshBulk));
      all.addEventListener("change", () => { rows.forEach(box => { box.checked = all.checked; }); refreshBulk(); });
      document.querySelector("#bulk-all").addEventListener("click", () => { rows.forEach(box => { box.checked = true; }); refreshBulk(); });
      document.querySelector("#bulk-pending").addEventListener("click", () => { rows.forEach(box => { box.checked = box.dataset.status === "PENDING"; }); refreshBulk(); });
      document.querySelector("#bulk-none").addEventListener("click", () => { rows.forEach(box => { box.checked = false; }); refreshBulk(); });
      approveButton.addEventListener("click", async () => {
        const ids = picked().filter(box => box.dataset.status === "PENDING").map(box => Number(box.dataset.id));
        if (!ids.length || !confirm(`Duyệt ${ids.length} câu chờ duyệt đã chọn?`)) return;
        approveButton.disabled = true;
        try { const result = await api("/api/questions/approve", { method: "POST", body: JSON.stringify({ ids }) }); bulkNote = `Đã duyệt ${result.approved} câu.`; } catch (error) { bulkNote = error.message; }
        load();
      });
      deleteButton.addEventListener("click", async () => {
        const ids = picked().map(box => Number(box.dataset.id));
        if (!ids.length || !confirm(`Xóa ${ids.length} câu đã chọn khỏi ngân hàng?\nCác đề đã tạo giữ bản sao riêng nên không bị ảnh hưởng. Không thể hoàn tác.`)) return;
        deleteButton.disabled = true;
        try { const result = await api("/api/questions/delete", { method: "POST", body: JSON.stringify({ ids }) }); bulkNote = `Đã xóa ${result.deleted} câu.`; } catch (error) { bulkNote = error.message; }
        load();
      });
      refreshBulk();
    }
    document.querySelectorAll(".copies").forEach(button => button.addEventListener("click", () => openCopies(Number(button.dataset.id))));
    document.querySelectorAll(".approve").forEach(button => button.addEventListener("click", async () => { await api(`/api/questions/${button.dataset.id}`, { method: "PUT", body: JSON.stringify({ status: "APPROVED" }) }); load(); }));
    document.querySelectorAll(".edit").forEach(button => button.addEventListener("click", () => { const question=loadedQuestions.find(item=>item.id===Number(button.dataset.id));const dialog=document.querySelector("#edit-dialog");dialog.dataset.id=button.dataset.id;document.querySelector('#edit-form textarea').value=JSON.stringify(canonical(question),null,2);document.querySelector("#edit-message").className="message";dialog.showModal(); }));
    document.querySelectorAll(".remove").forEach(button => button.addEventListener("click", async () => { if (confirm("Xóa câu hỏi này?")) { await api(`/api/questions/${button.dataset.id}`, { method: "DELETE" }); load(); } }));
  };
  document.querySelector("#filters").addEventListener("change", load);
  if (me.role === "ADMIN") {
    document.querySelector("#close-edit").addEventListener("click",()=>document.querySelector("#edit-dialog").close());
    document.querySelector("#close-copies").addEventListener("click",()=>document.querySelector("#copies-dialog").close());
    document.querySelector("#edit-form").addEventListener("submit",async event=>{event.preventDefault();const message=document.querySelector("#edit-message");try{const question=JSON.parse(new FormData(event.target).get("question"));await api(`/api/questions/${document.querySelector("#edit-dialog").dataset.id}`,{method:"PUT",body:JSON.stringify({question})});document.querySelector("#edit-dialog").close();load();}catch(error){showMessage(message,error.message,true);}});
    document.querySelector("#open-import").addEventListener("click", () => { const panel = document.querySelector("#import-panel"); panel.style.display = panel.style.display === "none" ? "block" : "none"; });
    const showReport = (message, report) => { message.innerHTML = importReportHtml(report); message.className = `message show${report.errors.length ? " error" : ""}`; };
    const showMultiReport = (message, results) => { message.innerHTML = multiImportReportHtml(results); message.className = `message show${results.some(({ report }) => report.errors.length) ? " error" : ""}`; };
    document.querySelector("#upload-form").addEventListener("submit", async event => {
      event.preventDefault(); const message = document.querySelector("#import-message");
      const dry = event.submitter?.dataset.dry === "1";
      const files = [...event.target.querySelector('input[name="file"]').files];
      if (!files.length) { showMessage(message, "Chưa chọn file", true); return; }
      // Mỗi file được gửi một request riêng (API chỉ nhận 1 file/lần); chạy tuần tự để tránh
      // nhiều request cùng ghi DB một lúc, rồi gộp báo cáo lại khi xong.
      const results = [];
      for (const [index, file] of files.entries()) {
        showMessage(message, `Đang xử lý ${index + 1}/${files.length}: ${file.name}...`);
        const body = new FormData(); body.append("file", file);
        try {
          const report = await api(`/api/materials/upload${dry ? "?dryRun=true" : ""}`, { method: "POST", body });
          results.push({ filename: file.name, report });
        } catch (error) {
          results.push({ filename: file.name, report: { dryRun: dry, imported: 0, updated: 0, skipped: 0, errors: [{ code: "REQUEST_FAILED", reason: error.message }], warnings: [] } });
        }
      }
      showMultiReport(message, results);
      const previewHost = document.querySelector("#import-preview");
      if (dry) {
        const signature = files.map(file => `${file.name}|${file.size}|${file.lastModified}`).join(";");
        previewHost.innerHTML = importPreviewHtml(results);
        bindImportPreview(previewHost, () => {
          const form = document.querySelector("#upload-form");
          const now = [...form.querySelector('input[name="file"]').files].map(file => `${file.name}|${file.size}|${file.lastModified}`).join(";");
          if (now !== signature) { showMessage(message, "Danh sách file đã đổi sau lần kiểm tra, hãy bấm Kiểm tra trước lại.", true); return; }
          form.requestSubmit(form.querySelector("button:not([data-dry])"));
        });
        if (previewHost.firstElementChild) previewHost.firstElementChild.scrollIntoView({ behavior: "smooth", block: "nearest" });
      } else { previewHost.innerHTML = ""; load(); }
    });
    document.querySelector("#paste-form").addEventListener("submit", async event => {
      event.preventDefault(); const message = document.querySelector("#import-message");
      const dry = event.submitter?.dataset.dry === "1";
      try {
        const content = new FormData(event.target).get("content");
        const result = await api(dry ? "/api/questions/validate" : "/api/questions/import", { method: "POST", body: JSON.stringify({ content }) });
        showReport(message, result);
        const previewHost = document.querySelector("#import-preview");
        if (dry) {
          previewHost.innerHTML = importPreviewHtml([{ filename: "Nội dung dán", report: result }]);
          bindImportPreview(previewHost, () => {
            const form = document.querySelector("#paste-form");
            if (new FormData(form).get("content") !== content) { showMessage(message, "Nội dung đã đổi sau lần kiểm tra, hãy bấm Kiểm tra trước lại.", true); return; }
            form.requestSubmit(form.querySelector("button:not([data-dry])"));
          });
        } else { previewHost.innerHTML = ""; load(); }
      } catch (error) { showMessage(message, error.message, true); }
    });
  }
  await load();
}

async function examNewPage() {
  if (me.role !== "ADMIN") { location.href = "/exams.html"; return; }
  const courses = await api("/api/courses");
  const host = document.querySelector("#exam-new");
  if (!courses.length) { host.innerHTML = `<div class="panel empty">Chưa có môn học nào. Hãy tạo môn và chủ đề ở mục Môn học trước.</div>`; return; }
  const requestedStrategy = new URLSearchParams(location.search).get("strategy") || "RANDOM";
  const remembered = Number(localStorage.getItem("smartexam:exam-course"));
  const firstCourse = courses.find(course => course.id === remembered) || courses[0];
  host.innerHTML = `<form id="generate-form" class="grid sidebar">
    <aside class="panel"><div class="field"><label for="title">Tên đề (không bắt buộc)</label><input id="title" name="title" type="text" maxlength="120" placeholder="Để trống để hệ thống tự đặt tên" autocomplete="off"></div><div class="field"><label for="count">Số câu</label><input id="count" name="count" type="number" min="1" max="100" value="20"></div><div class="field"><label for="minutes">Thời gian (phút)</label><input id="minutes" name="minutes" type="number" min="1" max="180" value="30"></div><div class="field"><span class="label">Chiến lược</span><div class="segmented">${[["RANDOM","Ngẫu nhiên"],["TOPIC","Theo chương"],["BALANCED","Cân bằng độ khó"],["WEAKNESS","Phần yếu"]].map(([value,label]) => `<label><input type="radio" name="strategy" value="${value}" ${value === requestedStrategy ? "checked" : ""}>${label}</label>`).join("")}</div><p class="muted" id="strategy-help" style="margin:6px 0 0;font-size:13px"></p></div><div class="field"><span class="label">Độ khó (thang 1-10)</span><div style="display:flex;gap:8px;align-items:center"><input id="minDifficulty" name="minDifficulty" type="number" min="1" max="10" value="1" style="width:72px"><span>đến</span><input id="maxDifficulty" name="maxDifficulty" type="number" min="1" max="10" value="10" style="width:72px"></div><p class="muted" style="margin:6px 0 0;font-size:13px">Dễ 1-3 · Vừa 4-5 · Khó 6-10. Chỉ chọn câu có độ khó trong khoảng này.</p></div><div id="generate-message" class="message"></div><button class="btn" type="submit" style="width:100%">Tạo đề</button></aside>
    <section class="panel">
      <h2 style="margin-top:0">1 · Môn học</h2>
      <div class="field" style="margin-bottom:6px"><select id="course-select" name="courseId" aria-label="Môn học">${courses.map(course => `<option value="${course.id}" ${course.id === firstCourse.id ? "selected" : ""}>${escapeHtml(course.code)} · ${escapeHtml(course.name)}</option>`).join("")}</select></div>
      <p class="muted" style="margin:0 0 18px;font-size:13px">Một đề chỉ lấy câu của một môn.</p>
      <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap"><h2 style="margin:0">2 · Chủ đề</h2><div style="display:flex;gap:8px"><button class="btn small secondary" type="button" id="topics-all">Chọn tất cả</button><button class="btn small secondary" type="button" id="topics-none">Bỏ chọn hết</button></div></div>
      <p class="muted" id="topic-count" style="margin:6px 0 12px"></p>
      <div class="checks" id="topic-checks"></div>
      <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;margin-top:25px"><h2 style="margin:0">3 · Tag</h2><input type="search" id="tag-search" placeholder="Tìm tag..." autocomplete="off" style="max-width:200px"></div>
      <p class="muted" style="margin:6px 0 12px">Câu được chọn phải có <strong>đủ mọi tag</strong> bạn bấm chọn (có thêm tag khác vẫn được). Không chọn tag = không lọc theo tag. Số bên cạnh là số câu còn lại nếu chọn thêm tag đó.</p>
      <div id="tag-groups"></div>
      <div class="availability" id="availability" aria-live="polite"></div>
    </section></form>`;
  const form = document.querySelector("#generate-form");
  const strategyHelp = { RANDOM: "Lấy ngẫu nhiên trong các chủ đề đã chọn (không chọn chủ đề nào thì lấy cả môn).", TOPIC: "Chia đều số câu cho từng chủ đề đã chọn, hoặc cho mọi chủ đề của môn nếu không chọn (mỗi chủ đề chênh nhau tối đa 1 câu).", BALANCED: "Rải đều chủ đề và bám tỷ lệ độ khó 35% dễ / 50% vừa / 15% khó.", WEAKNESS: "Ưu tiên chủ đề bạn làm yếu nhất." };
  const topicsChosen = new Set(), tagsChosen = new Set();
  let facets = null, ticket = 0, tagFilter = "";
  const submitButton = form.querySelector('button[type="submit"]');
  const countInput = form.querySelector("#count");

  const refreshStrategy = () => { const strategy = form.querySelector('input[name="strategy"]:checked'); form.querySelector("#strategy-help").textContent = strategyHelp[strategy ? strategy.value : "RANDOM"]; };
  const renderTopics = () => {
    const rows = facets.topics;
    document.querySelector("#topic-count").textContent = topicsChosen.size ? `Đã chọn ${topicsChosen.size}/${rows.length} chủ đề` : `Chưa chọn chủ đề nào: lấy tất cả ${rows.length} chủ đề của môn`;
    document.querySelector("#topic-checks").innerHTML = rows.map(topic => `<label class="check${topic.count ? "" : " dim"}"><input type="checkbox" name="topicIds" value="${topic.id}" ${topicsChosen.has(topic.id) ? "checked" : ""}><span><strong>${String(topic.orderIndex).padStart(2, "0")}</strong> · ${escapeHtml(topic.name)} <small class="muted">${topic.count} câu</small></span></label>`).join("");
  };
  const renderTags = () => {
    const groups = [["EXAM", "Loại đề"], ["SKILL", "Kỹ năng"]];
    const needle = tagFilter.trim().toLowerCase();
    const known = new Set(groups.map(([type]) => type));
    const html = groups.map(([type, label]) => {
      const rows = facets.tags.filter(tag => (tag.type === type || (type === "SKILL" && !known.has(tag.type))) && (!needle || tag.name.includes(needle)));
      return rows.length ? `<div class="tag-group"><div class="muted" style="font-size:12px;font-weight:700;margin:6px 0">${label}</div><div class="chips">${rows.map(tag => `<button type="button" class="chip${tag.selected ? " on" : ""}" data-tag="${escapeHtml(tag.name)}" ${!tag.selected && !tag.count ? "disabled" : ""}>${escapeHtml(tag.name)} <strong>${tag.count}</strong></button>`).join("")}</div></div>` : "";
    }).join("");
    document.querySelector("#tag-groups").innerHTML = html || `<p class="muted">${facets.tags.length ? "Không có tag khớp ô tìm." : "Các câu đã duyệt của môn này chưa có tag nào."}</p>`;
  };
  const renderAvailability = () => {
    if (!facets) return;
    const need = Number(countInput.value) || 0;
    const enough = facets.total >= need;
    document.querySelector("#availability").innerHTML = `<div class="avail ${enough ? "ok" : "short"}"><strong>${facets.total}</strong> câu đã duyệt phù hợp bộ lọc <span class="muted">(${facets.mcq} MCQ · ${facets.tf} Đúng/Sai · ${facets.easy} dễ · ${facets.medium} vừa · ${facets.hard} khó)</span>${enough ? "" : `<div>Cần ${need} câu, còn thiếu ${need - facets.total}. Nới bộ lọc hoặc giảm số câu.</div>`}</div>`;
    submitButton.disabled = !enough || facets.total === 0;
  };
  const refresh = async () => {
    const mine = ++ticket;
    const params = new URLSearchParams({ courseId: form.querySelector("#course-select").value, topicIds: [...topicsChosen].join(","), tags: [...tagsChosen].join(","), minDifficulty: form.querySelector("#minDifficulty").value || 1, maxDifficulty: form.querySelector("#maxDifficulty").value || 10 });
    try {
      const data = await api(`/api/exams/availability?${params}`);
      if (mine !== ticket) return;
      facets = data; renderTopics(); renderTags(); renderAvailability();
    } catch (error) { if (mine === ticket) { document.querySelector("#availability").innerHTML = `<div class="avail short">${escapeHtml(error.message)}</div>`; submitButton.disabled = true; } }
  };

  form.querySelector("#course-select").addEventListener("change", event => { localStorage.setItem("smartexam:exam-course", event.target.value); topicsChosen.clear(); tagsChosen.clear(); refresh(); });
  document.querySelector("#topic-checks").addEventListener("change", event => { const box = event.target.closest('input[name="topicIds"]'); if (!box) return; const id = Number(box.value); if (box.checked) topicsChosen.add(id); else topicsChosen.delete(id); refresh(); });
  document.querySelector("#topics-all").addEventListener("click", () => { facets.topics.forEach(topic => topicsChosen.add(topic.id)); refresh(); });
  document.querySelector("#topics-none").addEventListener("click", () => { topicsChosen.clear(); refresh(); });
  document.querySelector("#tag-groups").addEventListener("click", event => { const chip = event.target.closest("[data-tag]"); if (!chip) return; const tag = chip.dataset.tag; if (tagsChosen.has(tag)) tagsChosen.delete(tag); else tagsChosen.add(tag); refresh(); });
  document.querySelector("#tag-search").addEventListener("input", event => { tagFilter = event.target.value; if (facets) renderTags(); });
  form.addEventListener("change", event => { if (event.target.name === "strategy") refreshStrategy(); });
  ["#minDifficulty", "#maxDifficulty"].forEach(selector => form.querySelector(selector).addEventListener("change", refresh));
  countInput.addEventListener("input", renderAvailability);
  refreshStrategy();
  await refresh();

  form.addEventListener("submit", async event => {
    event.preventDefault(); const data = new FormData(event.target); const message = document.querySelector("#generate-message");
    const payload = { title: String(data.get("title") || "").trim(), count: Number(data.get("count")), timeLimitSec: Number(data.get("minutes")) * 60, strategy: data.get("strategy"), minDifficulty: Number(data.get("minDifficulty")) || 1, maxDifficulty: Number(data.get("maxDifficulty")) || 10, courseId: Number(data.get("courseId")), topicIds: [...topicsChosen], tags: [...tagsChosen] };
    try { const result = await api("/api/exams/generate", { method: "POST", body: JSON.stringify(payload) }); location.href = `/exam-take.html?id=${result.examId}`; } catch (error) { showMessage(message, error.message, true); }
  });
}

async function examTakePage() {
  const params = new URLSearchParams(location.search);
  const examId = params.get("id");
  const admin = me.role === "ADMIN";
  if (!admin && params.get("mode") && !["exam", "review"].includes(params.get("mode"))) { location.href = "/exams.html"; return; } // chế độ ôn tập đã bỏ
  // Chỉ còn: xem trước (admin), thi (tính giờ, chấm điểm) và làm lại tập câu hỏi cần làm lại (nộp bài, không đáp án/giải thích khi đang làm).
  const mode = admin ? "preview" : (params.get("mode") === "review" ? "review" : "exam");
  const timed = mode === "exam";
  const reviewRun = mode === "review";
  const canFlag = mode === "exam"; // chỉ khi thi mới đánh dấu để làm lại
  let data;
  let reviewCourse = null;
  if (reviewRun) {
    // Tập "cần làm lại" tách theo môn: chưa chọn môn thì chọn trước (tự vào luôn nếu chỉ một môn có câu cần làm lại).
    const overview = await api(`/api/progress/${me.id}`);
    const withItems = overview.filter(course => course.reviewCount > 0);
    const requested = Number(params.get("courseId"));
    reviewCourse = overview.find(course => course.id === requested) || (withItems.length === 1 ? withItems[0] : null);
    const host = document.querySelector("#exam-take");
    if (!withItems.length) { host.innerHTML = `<div class="panel empty">Chưa có câu nào cần làm lại. Câu làm sai hoặc câu bạn đánh dấu khi thi sẽ xuất hiện ở đây.</div><a class="btn secondary" href="/exams.html">Về danh sách đề</a>`; return; }
    if (!reviewCourse) {
      host.innerHTML = `<header class="page-head"><div><span class="eyebrow">Làm lại</span><h1>Chọn môn để làm lại</h1><p>Câu cần làm lại được tách theo môn học.</p></div></header>
        <div class="course-tabs">${withItems.map(course => `<a class="course-tab" href="/exam-take.html?mode=review&courseId=${course.id}"><strong>${escapeHtml(course.code)}</strong><small>${escapeHtml(course.name.replace(/^.*? [–-] /, ""))}</small><span class="muted">${course.reviewCount} câu cần làm lại</span></a>`).join("")}</div>`;
      return;
    }
    const questions = await api(`/api/review-set?courseId=${reviewCourse.id}`);
    if (!questions.length) { host.innerHTML = `<div class="panel empty">Môn ${escapeHtml(reviewCourse.code)} chưa có câu nào cần làm lại.</div><a class="btn secondary" href="/exam-take.html?mode=review">Chọn môn khác</a>`; return; }
    data = { exam: { title: "Làm lại · " + reviewCourse.code, examType: "REVIEW" }, questions };
  } else {
    if (!examId) throw new Error("Thiếu mã đề");
    data = await api(`/api/exams/${examId}`);
  }
  const flagged = new Set(canFlag ? (await api("/api/review-set")).filter(item => item.flagged).map(item => item.id) : []);
  let deadline = 0;
  if (timed) {
    const started = await api("/api/attempts/start", { method: "POST", body: JSON.stringify({ examId: Number(examId) }) });
    deadline = Date.now() + (Date.parse(started.expiresAt) - Date.parse(started.serverNow));
  }
  const answers = new Map(); let current = 0; let submitting = false;
  const label = { preview: "Xem trước · ", review: "Làm lại · ", exam: "Thi · " }[mode];
  const host = document.querySelector("#exam-take");
  const legend = canFlag ? `<div class="flag-legend muted" id="flag-legend"></div>` : "";
  const side = timed
    ? `<div id="timer" class="timer"></div><div class="question-nav" id="question-nav"></div>${legend}<button class="btn" id="submit-exam" style="width:100%;margin-top:16px">Nộp bài</button>`
    : reviewRun
      ? `<div class="muted" style="margin-bottom:10px">Không tính giờ. Đáp án và giải thích chỉ hiện sau khi nộp bài.</div><div class="question-nav" id="question-nav"></div><button class="btn" id="submit-exam" style="width:100%;margin-top:16px">Nộp bài</button>`
      : `<div class="question-nav" id="question-nav"></div><a class="btn secondary" href="/exams.html" style="width:100%;margin-top:16px">Về danh sách</a>`;
  host.innerHTML = `<header class="page-head"><div><span class="eyebrow">${label}${reviewRun ? "Tập câu hỏi" : escapeHtml(data.exam.examType)}</span><h1>${escapeHtml(data.exam.title)}</h1></div></header><div class="exam-layout"><aside class="panel exam-sidebar">${side}</aside><section id="question"></section></div>`;
  const isAnswered = question => { const value = answers.get(question.id); return question.qtype === "MCQ" ? Number.isInteger(value) : Array.isArray(value) && value.every(item => typeof item === "boolean"); };
  const flagText = on => on ? "★ Đã đánh dấu · bấm để bỏ" : "☆ Đánh dấu để làm lại";
  const renderNav = () => {
    if (canFlag) { const count = data.questions.filter(question => flagged.has(question.id)).length; const note = document.querySelector("#flag-legend"); if (note) note.textContent = count ? `★ ${count} câu đã đánh dấu` : "☆ Bấm sao ở mỗi câu để đánh dấu làm lại"; }
    document.querySelector("#question-nav").innerHTML = data.questions.map((question, index) => `<button class="${index === current ? "current" : ""} ${isAnswered(question) ? "done" : ""} ${flagged.has(question.id) ? "flagged" : ""}" data-index="${index}" title="${flagged.has(question.id) ? "Đã đánh dấu" : ""}">${index + 1}</button>`).join("");
    document.querySelectorAll("#question-nav button").forEach(button => button.addEventListener("click", () => { current = Number(button.dataset.index); render(); }));
  };
  const render = () => {
    const question = data.questions[current]; const value = answers.get(question.id);
    let choices;
    if (question.qtype === "MCQ") choices = question.options.map((option, index) => `<label class="option"><input type="radio" name="answer" value="${index}" ${value === index ? "checked" : ""}><strong>${"ABCD"[index]}.</strong><span>${richText(option)}</span></label>`).join("");
    else { const selected = value || [null, null, null, null]; choices = `<div class="tf-grid"><strong>Mệnh đề</strong><strong class="choice">Đúng</strong><strong class="choice">Sai</strong>${question.statements.map((statement, index) => `<span>${String.fromCharCode(97 + index)}. ${richText(statement)}</span><label class="choice"><input type="radio" name="tf-${index}" value="true" ${selected[index] === true ? "checked" : ""}></label><label class="choice"><input type="radio" name="tf-${index}" value="false" ${selected[index] === false ? "checked" : ""}></label>`).join("")}</div>`; }
    const flagButton = canFlag ? `<button class="flag-btn ${flagged.has(question.id) ? "on" : ""}" id="flag" type="button" aria-pressed="${flagged.has(question.id)}">${flagText(flagged.has(question.id))}</button>` : "";
    document.querySelector("#question").innerHTML = `<article class="question-card"><div style="display:flex;justify-content:space-between;gap:10px;align-items:center"><span class="badge ${question.qtype === "TF" ? "tf" : ""}">${question.qtype}</span>${question.examTitle ? `<span class="muted">${escapeHtml(question.examTitle)}</span>` : ""}<span class="muted">Câu ${current + 1} / ${data.questions.length}</span>${flagButton}</div><div class="question-content">${richText(question.content)}</div>${choices}<div class="exam-actions"><button class="btn secondary" id="prev" ${current === 0 ? "disabled" : ""}>← Trước</button><button class="btn" id="next" ${current === data.questions.length - 1 ? "disabled" : ""}>Tiếp →</button></div></article>`;
    document.querySelectorAll('input[name="answer"]').forEach(input => input.addEventListener("change", () => { answers.set(question.id, Number(input.value)); renderNav(); }));
    document.querySelectorAll('input[name^="tf-"]').forEach(input => input.addEventListener("change", () => { const index = Number(input.name.split("-")[1]); const currentValue = answers.get(question.id) || [null, null, null, null]; currentValue[index] = input.value === "true"; answers.set(question.id, currentValue); renderNav(); }));
    const flag = document.querySelector("#flag");
    if (flag) flag.addEventListener("click", async () => { const next = !flagged.has(question.id); try { await api(`/api/review-set/${question.id}`, { method: "PUT", body: JSON.stringify({ flagged: next }) }); if (next) flagged.add(question.id); else flagged.delete(question.id); flag.classList.toggle("on", next); flag.setAttribute("aria-pressed", String(next)); flag.textContent = flagText(next); renderNav(); } catch (error) { alert(error.message); } });
    document.querySelector("#prev").addEventListener("click", () => { if (current > 0) { current--; render(); } });
    document.querySelector("#next").addEventListener("click", () => { if (current < data.questions.length - 1) { current++; render(); } });
    renderNav();
  };
  const submit = async auto => {
    if (submitting) return;
    if (!auto && !confirm(`Nộp bài với ${[...answers.keys()].length}/${data.questions.length} câu đã trả lời?`)) return;
    submitting = true;
    try {
      if (reviewRun) {
        // Mọi câu trong lượt đều được gửi lên; câu bỏ trống tính là sai (ở lại trong tập).
        const payload = { courseId: reviewCourse.id, answers: data.questions.map(question => ({ questionId: question.id, selected: answers.has(question.id) ? answers.get(question.id) : null })) };
        const result = await api("/api/review/submit", { method: "POST", body: JSON.stringify(payload) });
        location.href = `/result.html?attemptId=${result.attempt.id}`;
        return;
      }
      const payload = { examId: Number(examId), answers: [...answers.entries()].map(([questionId, selected]) => ({ questionId, selected })) };
      const result = await api("/api/attempts", { method: "POST", body: JSON.stringify(payload) });
      sessionStorage.setItem("smartexam:last-result", JSON.stringify(result));
      location.href = "/result.html";
    } catch (error) { submitting = false; alert(error.message); if (/hết giờ/i.test(error.message)) location.href = "/exams.html"; }
  };
  if (timed || reviewRun) document.querySelector("#submit-exam").addEventListener("click", () => submit(false));
  if (timed) {
    const updateTimer = () => { const remaining = Math.max(0, deadline - Date.now()); const minutes = Math.floor(remaining / 60000), seconds = Math.floor((remaining % 60000) / 1000); document.querySelector("#timer").textContent = `${String(minutes).padStart(2, "0")}:${String(seconds).padStart(2, "0")}`; if (remaining <= 0) { clearInterval(timer); submit(true); } };
    const timer = setInterval(updateTimer, 1000); updateTimer();
  }
  render();
}

async function resultPage() {
  if (me.role !== "ADMIN") { const primary = document.querySelector("#result-primary"); primary.href = "/exams.html"; primary.textContent = "Danh sách đề"; }
  const attemptId = new URLSearchParams(location.search).get("attemptId");
  const raw = sessionStorage.getItem("smartexam:last-result");
  if (!attemptId && !raw) { document.querySelector("#result").innerHTML = `<div class="panel empty">Chưa có kết quả trong phiên này.</div>`; return; }
  const data = attemptId ? await api(`/api/attempts/${attemptId}`) : JSON.parse(raw); const percent = data.maxScore ? Math.round(data.attempt.score / data.maxScore * 100) : 0;
  const answerChoices = item => {
    if (item.qtype === "MCQ") {
      const selected = Number.isInteger(item.selected) ? item.selected : null;
      return `<div class="result-choices">${(item.options || []).map((option, index) => {
        const correct = index === item.correctAnswer, chosen = index === selected;
        const state = correct ? " correct" : chosen ? " incorrect" : "";
        return `<div class="result-choice${state}"><strong>${"ABCD"[index]}.</strong><span>${richText(option)}</span>${chosen ? `<span class="answer-tag">Bạn chọn</span>` : ""}${correct ? `<span class="answer-tag">Đáp án đúng</span>` : ""}</div>`;
      }).join("")}</div>`;
    }
    const selected = Array.isArray(item.selected) ? item.selected : [];
    return `<div class="result-tf"><div class="result-tf-head"><span>Mệnh đề</span><span>Đúng</span><span>Sai</span></div>${(item.options || []).map((statement, index) => {
      const answer = Array.isArray(item.correctAnswer) ? item.correctAnswer[index] : null;
      const chosen = typeof selected[index] === "boolean" ? selected[index] : null;
      const valueCell = value => {
        const correct = answer === value, isChosen = chosen === value;
        const state = correct ? " correct" : isChosen ? " incorrect" : "";
        return `<span class="result-tf-value${state}">${value ? "Đúng" : "Sai"}${isChosen ? " · Bạn chọn" : ""}</span>`;
      };
      return `<div class="result-tf-row"><span>${String.fromCharCode(97 + index)}. ${richText(statement)}</span>${valueCell(true)}${valueCell(false)}</div>`;
    }).join("")}</div>`;
  };
  const tutorial = item => {
    const steps = [
      ["Phân tích", item.analysis || "Chưa có nội dung."],
      ["Hint", item.hint || "Chưa có nội dung."],
      ["Suy nghĩ", item.reasoning || (item.explanations || []).filter(Boolean).join("\n") || "Chưa có nội dung."],
      ["Lời giải", item.solution || "Chưa có nội dung."]
    ];
    return `<div class="tutorial" data-tutorial>${steps.map(([title,content],step) => `<section class="tutorial-step"><button class="tutorial-trigger" type="button" data-step="${step}" aria-expanded="false" ${step === 0 ? "" : "disabled"}><span class="tutorial-number">${step + 1}</span><span>${title}</span></button><div class="tutorial-content" hidden><div class="tutorial-text">${richText(content)}</div></div></section>`).join("")}</div>`;
  };
  const isReview = data.attempt.kind === "REVIEW";
  const report = data.report;
  const reportHtml = !report ? "" : `<section class="panel report" style="margin-bottom:18px"><h2>Báo cáo lần làm lại</h2>
    <p><strong>Đúng ${report.correct}/${report.total} câu (${report.percent}%)</strong>${report.previous ? ` · lần làm lại trước: ${report.previous.score.toFixed(2)}/${report.previous.maxScore}` : ""}</p>
    <p class="${report.remaining ? "" : "muted"}">${report.remaining ? `Trong tập còn <strong>${report.remaining}</strong> câu cần làm lại.` : "Tập câu hỏi cần làm lại đã hết."}</p>
    ${report.byTopic.some(topic => topic.wrong) ? `<h3>Sai theo chủ đề</h3><div class="table-wrap"><table><thead><tr><th>Chủ đề</th><th>Sai / Tổng</th><th></th></tr></thead><tbody>${report.byTopic.filter(topic => topic.wrong).map(topic => `<tr><td>${escapeHtml(topic.topic)}</td><td><strong>${topic.wrong}</strong> / ${topic.total}</td><td>${topic.hasSummary ? `<button class="btn small secondary summary-open" type="button" data-id="${topic.topicId}" data-name="${escapeHtml(topic.topic)}">Ôn lý thuyết</button>` : ""}</td></tr>`).join("")}</tbody></table></div>` : ""}
    ${report.wrongItems.length ? `<h3>Câu còn sai (${report.wrongItems.length})</h3><div class="table-wrap"><table><thead><tr><th>Câu</th><th>Đề</th><th>Độ khó</th><th>Số lần đã sai</th></tr></thead><tbody>${report.wrongItems.map(item => `<tr><td><a href="#q-${item.questionId}" class="jump" data-target="q-${item.questionId}">${escapeHtml(item.preview)}</a></td><td>${escapeHtml(item.examTitle)}</td><td>${item.difficulty}/10</td><td>${item.timesWrong}</td></tr>`).join("")}</tbody></table></div>` : ""}
    <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:12px">${report.remaining ? `<a class="btn" href="/exam-take.html?mode=review${report.courseId ? `&courseId=${report.courseId}` : ""}">Làm lại tiếp</a>` : ""}<a class="btn secondary" href="/exams.html">Về danh sách đề</a></div></section>`;
  document.querySelector("#result").innerHTML = `${isReview ? `<h2 style="margin:0 0 12px">Kết quả làm lại tập câu hỏi</h2>` : ""}<section class="score-band"><div class="score-number">${data.attempt.score.toFixed(2)}</div><div><strong>${percent}% · ${data.maxScore} điểm tối đa</strong><div class="muted">${new Date(data.attempt.submittedAt).toLocaleString("vi-VN")}</div></div></section>${reportHtml}${data.results.map((item,index) => { const correct = item.score === 1; return `<details class="result-item ${correct ? "is-correct" : "is-incorrect"}" id="q-${item.questionId}" ${index===0 && !isReview?"open":""}><summary><span>Câu ${index+1} · ${item.score.toFixed(2)} điểm</span><span class="result-status ${correct ? "correct" : "incorrect"}" aria-label="${correct ? "Đúng" : "Sai"}">${correct ? "✓ Đúng" : "✗ Sai"}</span></summary><div class="result-body"><div class="question-content">${richText(item.content)}</div>${answerChoices(item)}${me.role === "ADMIN" || isReview ? "" : `<button class="btn small secondary" type="button" data-flag="${item.questionId}"></button>`}${tutorial(item)}</div></details>`; }).join("")}`;
  document.querySelectorAll(".summary-open").forEach(button => button.addEventListener("click", () => openSummary(Number(button.dataset.id), button.dataset.name)));
  document.querySelectorAll(".jump").forEach(link => link.addEventListener("click", event => { event.preventDefault(); const target = document.getElementById(link.dataset.target); if (target) { target.open = true; target.scrollIntoView({ behavior: "smooth", block: "start" }); } }));
  if (me.role !== "ADMIN" && !isReview) {
    const flagged = new Set((await api("/api/review-set")).filter(item => item.flagged).map(item => item.id));
    document.querySelectorAll("[data-flag]").forEach(button => {
      const id = Number(button.dataset.flag);
      const paint = () => { button.textContent = flagged.has(id) ? "★ Đã đánh dấu" : "☆ Đánh dấu làm lại"; };
      paint();
      button.addEventListener("click", async () => { const next = !flagged.has(id); try { await api(`/api/review-set/${id}`, { method: "PUT", body: JSON.stringify({ flagged: next }) }); if (next) flagged.add(id); else flagged.delete(id); paint(); } catch (error) { alert(error.message); } });
    });
  }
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
  const pages = { dashboard: dashboardPage, courses: coursesPage, bank: bankPage, exams: examsPage, "exam-new": examNewPage, "exam-manage": examManagePage, "exam-take": examTakePage, result: resultPage };
  try { await pages[page](); } catch (error) { const main=document.querySelector("main");main.innerHTML=`<div class="panel"><h2>Không thể tải trang</h2><p class="muted">${escapeHtml(error.message)}</p><a class="btn secondary" href="/dashboard.html">Về tổng quan</a></div>`; }
}

start();

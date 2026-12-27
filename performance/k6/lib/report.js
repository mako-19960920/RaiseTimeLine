// 結果を、日本語の HTML と、前後を比べるための JSON にまとめる
import { APIS } from './api.js';

/**
 * k6 は、基準（thresholds）を書いた項目だけを、API ごとに分けて結果に入れる。
 * そこで、速さを判定しない API にも、必ず通る基準（最大値が0以上）を書いておく。
 */
export function reportThresholds() {
  const thresholds = {};
  for (const api of Object.keys(APIS)) {
    thresholds[`http_req_duration{api:${api}}`] = ['max>=0'];
    thresholds[`api_ok{api:${api}}`] = ['rate==1'];
  }
  return thresholds;
}

/** HTML で特別な意味を持つ文字を、ただの文字にする */
const escapeHtml = (text) =>
  String(text).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]);

const ms = (value) => (value === undefined ? '-' : value.toFixed(1));

/**
 * handleSummary の結果を作る。data には、setup() が返した値（トークンなど）も入ることがあるので、
 * data をそのまま保存せず、必要な数字だけを取り出す。
 */
export function buildSummary(data, { title, conditions, note }) {
  const rows = Object.entries(APIS).map(([api, label]) => {
    const time = (data.metrics[`http_req_duration{api:${api}}`] || { values: {} }).values;
    const ok = (data.metrics[`api_ok{api:${api}}`] || { values: {} }).values;
    const count = (ok.passes || 0) + (ok.fails || 0);
    // 1回も呼べなかった API も、確かめられていないので不合格にする
    return { api, label, count, fails: ok.fails || 0, med: time.med, max: time.max, passed: count > 0 && ok.fails === 0 };
  });
  const passed = rows.every((row) => row.passed);
  const json = { title, conditions, finishedAt: new Date().toISOString(), passed, apis: rows };

  const verdict = (ok) => `<td class="${ok ? 'ok' : 'ng'}">${ok ? '合格' : '不合格'}</td>`;
  const html = `<!doctype html>
<html lang="ja"><head><meta charset="UTF-8"><title>${escapeHtml(title)}</title>
<style>
body{font-family:"Yu Gothic UI",Meiryo,sans-serif;max-width:900px;margin:32px auto;padding:0 16px;color:#222}
table{border-collapse:collapse;width:100%}th,td{border:1px solid #ccc;padding:6px 10px;text-align:left}th{background:#f3f4f6}
.num{text-align:right}.ok{color:#137333;font-weight:bold}.ng{color:#b3261e;font-weight:bold}
</style></head><body>
<h1>${escapeHtml(title)}</h1>
<p>結果：<span class="${passed ? 'ok' : 'ng'}">${passed ? '合格' : '不合格'}</span></p>
<ul>${conditions.map((c) => `<li>${escapeHtml(c)}</li>`).join('')}</ul>
<table><thead><tr><th>API</th><th>呼んだ回数</th><th>期待と違った回数</th><th>中央値（ミリ秒）</th><th>最大（ミリ秒）</th><th>結果</th></tr></thead>
<tbody>${rows
    .map(
      (r) =>
        `<tr><td>${escapeHtml(r.label)}</td><td class="num">${r.count}</td><td class="num">${r.fails}</td><td class="num">${ms(r.med)}</td><td class="num">${ms(r.max)}</td>${verdict(r.passed)}</tr>`,
    )
    .join('\n')}</tbody></table>
<p>${escapeHtml(note)}</p>
</body></html>
`;

  const text = [
    '',
    `===== ${title}：${passed ? '合格' : '不合格'} =====`,
    ...rows.map((r) => `${r.passed ? '○' : '×'} ${r.label}：${r.count} 回、期待と違った ${r.fails} 回、最大 ${ms(r.max)} ミリ秒`),
    '',
  ].join('\n');

  // 保存する場所（拡張子より前）は、run-perf.ps1 が渡す
  return {
    [`${__ENV.PERF_OUT}.html`]: html,
    [`${__ENV.PERF_OUT}.json`]: JSON.stringify(json, null, 2),
    stdout: text,
  };
}

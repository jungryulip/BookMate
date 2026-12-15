// ============================================
// 테스트 결과 요약 → PR 코멘트 + Actions 실행 요약(Job Summary)
//
// actions/github-script에서 호출합니다:
//   const report = require('./.github/scripts/test-report.js');
//   await report({ github, context, core });
//
// - backend/target/surefire-reports(단위), failsafe-reports(통합)의 TEST-*.xml을 읽어 집계
// - PR이면 코멘트를 하나만 유지하며 매 실행마다 갱신(마커 주석으로 찾음)
// - 외부 라이브러리 없이 Node 기본 모듈만 사용
// ============================================
const fs = require('fs');
const path = require('path');

const MARKER = '<!-- bookmate-test-report -->';
const MAX_FAILURES = 20;

function attrs(text) {
    const result = {};
    for (const m of text.matchAll(/([\w:-]+)="([^"]*)"/g)) result[m[1]] = decode(m[2]);
    return result;
}

function decode(value) {
    return value
        .replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&quot;/g, '"')
        .replace(/&apos;/g, "'").replace(/&#10;/g, ' ').replace(/&#13;/g, '').replace(/&amp;/g, '&');
}

/** 한 폴더의 TEST-*.xml을 집계합니다. 폴더가 없으면 null. */
function collect(dir) {
    if (!fs.existsSync(dir)) return null;
    const files = fs.readdirSync(dir).filter(f => /^TEST-.*\.xml$/.test(f));
    if (files.length === 0) return null;

    const total = { tests: 0, failed: 0, skipped: 0, time: 0, failures: [] };
    for (const file of files) {
        const xml = fs.readFileSync(path.join(dir, file), 'utf8');
        const suite = xml.match(/<testsuite\b([^>]*)>/);
        if (!suite) continue;
        const a = attrs(suite[1]);
        total.tests += Number(a.tests || 0);
        total.failed += Number(a.failures || 0) + Number(a.errors || 0);
        total.skipped += Number(a.skipped || 0);
        total.time += Number(a.time || 0);

        for (const tc of xml.matchAll(/<testcase\b([^>]*?)(?:\/>|>([\s\S]*?)<\/testcase>)/g)) {
            const body = tc[2] || '';
            const problem = body.match(/<(failure|error)\b([^>]*)>/) || body.match(/<(failure|error)\b([^>]*)\/>/);
            if (!problem) continue;
            const t = attrs(tc[1]);
            const p = attrs(problem[2]);
            const cls = (t.classname || '').split('.').pop();
            total.failures.push({
                name: `${cls}.${t.name}`,
                message: (p.message || p.type || problem[1]).replace(/\s+/g, ' ').trim().slice(0, 300),
            });
        }
    }
    return total;
}

/** 실패 메시지의 <, >, | 가 HTML 태그나 표로 해석되지 않도록 이스케이프 */
function escapeMarkdown(text) {
    return text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/\|/g, '\\|');
}

function row(label, r) {
    if (!r) return `| ${label} | - | - | - | - | 실행 안 됨 |`;
    const passed = r.tests - r.failed - r.skipped;
    return `| ${label} | ${r.tests} | ${passed} | ${r.failed} | ${r.skipped} | ${r.time.toFixed(1)}초 |`;
}

/** 마크다운 요약을 만듭니다. */
function buildMarkdown({ unit, integration, sha, runUrl }) {
    const lines = [MARKER];
    if (!unit && !integration) {
        lines.push('## ⚠️ 테스트 결과를 찾지 못했습니다');
        lines.push('', '컴파일 등 테스트 이전 단계에서 실패했을 수 있습니다. 실행 로그를 확인해 주세요.');
    } else {
        const all = [unit, integration].filter(Boolean);
        const sum = all.reduce((s, r) => ({
            tests: s.tests + r.tests, failed: s.failed + r.failed,
            skipped: s.skipped + r.skipped, time: s.time + r.time,
            failures: s.failures.concat(r.failures),
        }), { tests: 0, failed: 0, skipped: 0, time: 0, failures: [] });

        lines.push(sum.failed === 0
            ? `## ✅ 테스트 통과 (${sum.tests - sum.skipped}/${sum.tests})`
            : `## ❌ 테스트 실패 ${sum.failed}건 (${sum.tests}개 중)`);
        lines.push('',
            '| 구분 | 전체 | 통과 | 실패 | 건너뜀 | 시간 |',
            '| :--- | ---: | ---: | ---: | ---: | ---: |',
            row('단위 테스트', unit),
            row('통합 테스트', integration),
            row('**합계**', sum));

        if (integration && integration.tests > 0 && integration.skipped === integration.tests) {
            lines.push('', '> 통합 테스트가 모두 건너뛰어졌습니다. Docker를 사용할 수 없는 환경일 수 있습니다.');
        }
        if (sum.failures.length > 0) {
            lines.push('', `<details open><summary>실패한 테스트 ${sum.failures.length}건</summary>`, '');
            for (const f of sum.failures.slice(0, MAX_FAILURES)) {
                lines.push(`- \`${f.name}\` — ${escapeMarkdown(f.message)}`);
            }
            if (sum.failures.length > MAX_FAILURES) {
                lines.push(`- 외 ${sum.failures.length - MAX_FAILURES}건은 실행 결과의 \`test-reports\`에서 확인하세요.`);
            }
            lines.push('', '</details>');
        }
    }
    const meta = [];
    if (sha) meta.push(`커밋 \`${sha.slice(0, 7)}\``);
    if (runUrl) meta.push(`[실행 로그·리포트 보기](${runUrl})`);
    if (meta.length) lines.push('', meta.join(' · '));
    return lines.join('\n') + '\n';
}

/** PR 코멘트를 하나만 유지: 기존 것이 있으면 수정, 없으면 새로 작성. */
async function upsertComment(github, context, body) {
    const { owner, repo } = context.repo;
    const issue_number = context.payload.pull_request.number;
    const comments = await github.paginate(github.rest.issues.listComments, { owner, repo, issue_number, per_page: 100 });
    const existing = comments.find(c => c.user?.type === 'Bot' && c.body?.includes(MARKER));
    if (existing) {
        await github.rest.issues.updateComment({ owner, repo, comment_id: existing.id, body });
    } else {
        await github.rest.issues.createComment({ owner, repo, issue_number, body });
    }
}

module.exports = async function report({ github, context, core }, baseDir = 'backend/target') {
    const unit = collect(path.join(baseDir, 'surefire-reports'));
    const integration = collect(path.join(baseDir, 'failsafe-reports'));
    const sha = context.payload.pull_request?.head?.sha || context.sha;
    const runUrl = `${context.serverUrl}/${context.repo.owner}/${context.repo.repo}/actions/runs/${context.runId}`;
    const body = buildMarkdown({ unit, integration, sha, runUrl });

    await core.summary.addRaw(body.replace(MARKER, '')).write();
    if (context.payload.pull_request) {
        try {
            await upsertComment(github, context, body);
        } catch (error) {
            // 포크에서 온 PR은 토큰이 읽기 전용이라 코멘트를 쓸 수 없음 → 테스트 결과는 실행 요약으로만 남기고 실패 처리하지 않음
            core.warning(`PR 코멘트를 남기지 못했습니다: ${error.message}`);
        }
    }
};

module.exports.collect = collect;
module.exports.buildMarkdown = buildMarkdown;

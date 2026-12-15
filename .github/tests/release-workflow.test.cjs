// Run: npm test --prefix .github/tests (after npm ci). No real GitHub calls.
const {test} = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const {spawnSync} = require('node:child_process');
const YAML = require('yaml');

const jobs = YAML.parse(fs.readFileSync(
  path.resolve(__dirname, '../workflows/ci.yml'), 'utf8')).jobs;
const candidate = jobs['release-please'].steps.find(s => s.id === 'candidate');
const releaseSteps = jobs.release.steps;
const verify = releaseSteps.find(s => s.run?.includes('gh release view'));
const download = releaseSteps.find(s => s.run?.includes('gh run download'));
const upload = releaseSteps.find(s => s.run?.includes('gh release upload'));
const A = 'a'.repeat(40), B = 'b'.repeat(40), older = 'c'.repeat(40);

function fixture(t) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'vimutti-release-'));
  t.after(() => fs.rmSync(dir, {recursive: true, force: true}));
  fs.mkdirSync(`${dir}/bin`);
  const state = {main: B, merged: A, associated: true, tagSha: A};
  fs.writeFileSync(`${dir}/bin/gh`, `#!${process.execPath}
const fs = require('node:fs');
const assert = require('node:assert/strict');
const {spawnSync} = require('node:child_process');
const args = process.argv.slice(2);
const state = JSON.parse(fs.readFileSync(process.env.MOCK_STATE));
if (args[0] === 'api') {
  const endpoint = args.find(a => a.startsWith('repos/'));
  let data;
  if (new RegExp('^repos/test/repo/commits/[abc]{40}/pulls$').test(endpoint)) {
    data = state.associated ? [{number: 17, merged_at: '2026-12-15',
      base: {ref: 'main'}, head: {ref: 'release-please--branches--main'},
      labels: [{name: 'autorelease: pending'}]}] : [];
  } else if (endpoint === 'repos/test/repo/pulls/17') data = {merge_commit_sha: state.merged};
  else if (endpoint === 'repos/test/repo/commits/main') data = {sha: state.main};
  else if (endpoint === 'repos/test/repo/commits/refs/tags/v0.2.0') data = {sha: state.tagSha};
  else throw new Error('Unexpected API endpoint: ' + endpoint);
  const result = spawnSync('jq', ['-r', args[args.indexOf('--jq') + 1]],
    {input: JSON.stringify(data), encoding: 'utf8'});
  process.stdout.write(result.stdout); process.stderr.write(result.stderr);
  process.exit(result.status);
} else if (args[0] === 'release' && args[1] === 'view') {
  assert.deepEqual(args, ['release', 'view', 'v0.2.0', '--json', 'tagName', '--jq', '.tagName']);
  console.log('v0.2.0');
} else if (args[0] === 'run' && args[1] === 'download') {
  assert.deepEqual(args, ['run', 'download', '101', '--name', 'unsigned-production-apk', '--dir', 'release-apk']);
  fs.mkdirSync('release-apk');
  fs.writeFileSync('release-apk/app-release-unsigned.apk', 'APK from run 101');
} else if (args[0] === 'release' && args[1] === 'upload') {
  assert.deepEqual(args, ['release', 'upload', 'v0.2.0', 'vimutti-v0.2.0.apk#Production APK']);
  fs.copyFileSync('vimutti-v0.2.0.apk', 'uploaded.apk');
} else throw new Error('Unexpected gh command: ' + args.join(' '));
`, {mode: 0o755});
  function run(step, env = {}) {
    fs.writeFileSync(`${dir}/state.json`, JSON.stringify(state));
    fs.writeFileSync(`${dir}/output`, '');
    fs.writeFileSync(`${dir}/step.sh`, step.run);
    const result = spawnSync('bash', [`${dir}/step.sh`], {cwd: dir, encoding: 'utf8',
      env: {...process.env, PATH: `${dir}/bin:${process.env.PATH}`,
        MOCK_STATE: `${dir}/state.json`, GH_TOKEN: 'mock-only', GH_REPO: 'test/repo',
        GITHUB_OUTPUT: `${dir}/output`, BUILD_SHA: A, RELEASE_SHA: A,
        TAG: 'v0.2.0', RUN_ID: '101', ...env}});
    return {...result, output: fs.readFileSync(`${dir}/output`, 'utf8')};
  }
  return {dir, state, run};
}

function succeeds(result) {
  assert.equal(result.status, 0, result.stderr);
}

test('only the exact tested release merge is eligible after main advances', t => {
  const f = fixture(t); // Main is B; all three commits are associated with release PR 17.
  for (const build of [older, B, A]) {
    const result = f.run(candidate, {BUILD_SHA: build});
    succeeds(result);
    assert.equal(result.output.includes('matched=true'), build === A);
  }
  f.state.associated = false;
  const ordinary = f.run(candidate);
  succeeds(ordinary);
  assert.equal(ordinary.output, '');
});

test('matching release/tag passes, wrong release SHA or tag fails before signing', t => {
  const f = fixture(t);
  const signing = releaseSteps.find(s => s.env?.SIGNING_KEYSTORE_BASE64);
  assert(releaseSteps.indexOf(verify) < releaseSteps.indexOf(signing));
  succeeds(f.run(verify));
  assert.notEqual(f.run(verify, {RELEASE_SHA: B}).status, 0);
  f.state.tagSha = B;
  assert.notEqual(f.run(verify).status, 0);
});

test('download and upload preserve the APK from this workflow run', t => {
  const f = fixture(t);
  assert.equal(download.env.RUN_ID, '${{ github.run_id }}');
  succeeds(f.run(download));
  // Signing is outside these tests; use the downloaded bytes as its output.
  fs.copyFileSync(`${f.dir}/release-apk/app-release-unsigned.apk`,
    `${f.dir}/release-apk/app-release.apk`);
  succeeds(f.run(upload));
  assert.equal(fs.readFileSync(`${f.dir}/uploaded.apk`, 'utf8'), 'APK from run 101');
});

test('a tag moved after verification is rejected before upload', t => {
  const f = fixture(t);
  succeeds(f.run(verify));
  fs.mkdirSync(`${f.dir}/release-apk`);
  fs.writeFileSync(`${f.dir}/release-apk/app-release.apk`, 'signed APK');
  f.state.tagSha = B;
  assert.notEqual(f.run(upload).status, 0);
  assert.equal(fs.existsSync(`${f.dir}/uploaded.apk`), false);
});

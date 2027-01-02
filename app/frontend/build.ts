// 화면 스크립트를 한 파일로 묶는다. Node가 타입을 지우고 바로 실행한다 (node build.ts).
// 타입 검사는 여기서 하지 않는다. `npm run typecheck`(tsc)가 맡는다.
import * as esbuild from 'esbuild';
import { fileURLToPath } from 'node:url';

const watch = process.argv.includes('--watch');
const outdirArg = process.argv.find((arg) => arg.startsWith('--outdir='));
// Gradle은 --outdir로 build/ 밑을 넘긴다. 직접 실행하면 같은 자리에 쓴다.
const outdir = outdirArg?.slice('--outdir='.length)
    ?? fileURLToPath(new URL('../build/generated/frontend/static/js', import.meta.url));

const options: esbuild.BuildOptions = {
    entryPoints: { wangnyeon: fileURLToPath(new URL('src/main.ts', import.meta.url)) },
    outdir,
    bundle: true,
    format: 'esm',
    target: ['es2022'],
    minify: !watch,
    sourcemap: 'linked',
    legalComments: 'none',
    logLevel: 'info',
};

if (watch) {
    const context = await esbuild.context(options);
    await context.watch();
} else {
    await esbuild.build(options);
}

import { build } from 'vite';
import { copyFile, mkdir, readFile, writeFile } from 'node:fs/promises';

const result = await build({
  define: { 'process.env.NODE_ENV': JSON.stringify('production') },
  build: {
    write: false,
    lib: { entry: 'src/main.tsx', name: 'Argus', formats: ['iife'] },
  },
});
const files = result[0].output;
const js = files.find(f => f.type === 'chunk').code;
const css = files.find(f => f.fileName.endsWith('.css')).source;
const logo = 'data:image/png;base64,' + await readFile('public/argus.png', 'base64');
const fontLicense = await readFile('public/fonts/OFL.txt', 'utf8');
const html = (await readFile('index.html','utf8'))
  .replace(/<link rel="preload"[^>]+>/g, '')
  .replace('<head>', () => '<head>\n<!-- Montserrat\n' + fontLicense + '-->')
  .replace('</head>', () => '<style>' + css + '</style></head>')
  .replace('<script type="module" src="/src/main.tsx"></script>',
    () => '<script>' + js.replaceAll('</script', '<\\/script') + '</script>')
  .replaceAll('/argus.png',logo);
await mkdir('dist', { recursive: true });
await writeFile('dist/Argus-Landing.html', html);
await writeFile('dist/Argus-Twin.html', html.replace('<html lang="en">', '<html lang="ru" data-twin>'));
for (const file of ['Argus-Flyer.pdf', 'Argus-Pitch.pdf']) {
  await copyFile('public/' + file, 'dist/' + file);
}

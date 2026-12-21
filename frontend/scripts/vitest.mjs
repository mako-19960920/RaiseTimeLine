// npm test から動く。Vitest を動かす前に、今のフォルダのドライブ名を大文字にそろえる。
//
// Windows では、ターミナルの今のフォルダが、小文字のドライブ名（c:\...）になることがある（VS Code や Cursor のターミナルで起きやすい）。
// そのままだと、Vitest の本体とテストのファイルが、c:\... と C:\... の別の場所から読み込まれたことになり、
// テストが1件も動かないことがある。
import path from 'node:path';
import { pathToFileURL } from 'node:url';

const cwd = process.cwd().replace(/^[a-z]:/, (drive) => drive.toUpperCase());
process.chdir(cwd);
await import(pathToFileURL(path.join(cwd, 'node_modules', 'vitest', 'vitest.mjs')).href);

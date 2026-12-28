# CrossEmmet

A Kotlin JetBrains plugin that expands CSS property initials, including logical and modern properties, in CSS, SCSS, and XCSS files.

## Usage

Type an abbreviation inside a declaration block: completion opens automatically and refreshes as you type, including numbers and units. Press Enter to accept the selected **CrossEmmet** expansion. You can also invoke **Expand CrossEmmet Abbreviation** through Find Action and assign a shortcut under Settings → Keymap.

| Input | Expansion |
| --- | --- |
| `mi16` | `margin-inline: 16px;` |
| `w12` | `width: 12px;` |
| `w100p` | `width: 100%;` |
| `hf`, `hfc` | `height: fit-content;` |
| `wf`, `wfc` | `width: fit-content;` |
| `wmic` | `width: min-content;` |
| `wmac` | `width: max-content;` |
| `miiszfc` | `min-inline-size: fit-content;` |
| `ma` | `margin: auto;` |
| `tac` | `text-align: center;` |
| `df` | `display: flex;` |
| `jcc` | `justify-content: center;` |
| `aic` | `align-items: center;` |
| `mis-8` | `margin-inline-start: -8px;` |
| `mi1.5rem` | `margin-inline: 1.5rem;` |
| `pbs0` | `padding-block-start: 0;` |
| `fg1` | `flex-grow: 1;` |
| `mis` | `margin-inline-start: ;` with the caret before `;` |
| `bd` | `border: ;` with the caret before `;` |
| `bgc` | `background-color: ;` with the caret before `;` |
| `bdrs8` | `border-radius: 8px;` |

Property initials use the first letter of each hyphen-separated property word. Single-word properties use one letter. Common CSS aliases are also supported, including `bg`, `bgc`, `bd`, `bdrs`, `fz`, `pos`, and `fxg`. Aliases use the same numeric rules as initials (`bdrs8` → `border-radius: 8px;`). Collisions are intentional: completion lists all matches, and the action opens a chooser. Common alias targets appear first; for example, `op` offers `opacity` before `object-position`. Existing initials remain available: `bc` still offers `background-color` and `border-color`, and `mi` offers `margin-inline` and `max-inline-size`. This is a curated vocabulary, rather than full Emmet syntax.

Numbers can be signed decimals. Lengths default to `px`, times to `ms`, and angles to `deg`. Unitless properties retain bare numbers; integer properties reject fractions. Explicit length units, percentages, time units, and angle units are accepted only for their corresponding categories. Use `%` or its alias `p` for percentages (`w100p` → `width: 100%;`). Unitless length zero stays `0`.

Common property/value shortcuts use no colon: `df`, `dg`, `jcc`, `jcsb`, `aic`, `fdc`, `fww`, `posa`, `tac`, `oh`, `cp`, and more. The catalog covers sizing, spacing, layout, flex/grid alignment, typography, overflow, backgrounds, borders, scrolling, animation, interaction, and containment. Sizing uses `f` or `fc` for `fit-content`, `mic` for `min-content`, and `mac` for `max-content`, including min/max dimensions and flex-basis. Logical sizing aliases are `isz`, `bsz`, `miisz`, `maisz`, `mibsz`, and `mabsz` for inline/block size and their min/max variants; they also accept numbers (`isz16` → `inline-size: 16px;`).

New keyword shortcuts combine property initials or common property aliases with curated keyword suffixes. A keyword's first letter is also accepted when unambiguous. Suffixes distinguish values such as `nm` (normal), `nw` (nowrap), `tk` (thick), `bt` (both), `bl` (baseline), `sm` (smaller), and `lg` (larger). Existing shortcuts retain their meanings; new combinations that clash with bare properties or other declarations are omitted. Use `wmic` or `wmac` for min/max-content; `wm` retains its existing `writing-mode` meaning. Exact keyword shortcuts take precedence over property aliases and initials; numeric suffixes still work (`aic` → `align-items: center;`, `aic2` → `animation-iteration-count: 2;`). See the full generated catalog below. Complex values, colors, functions, chained declarations, and custom aliases are not abbreviated; expand the property alone and enter its value normally.

Expansion works in declaration positions, including nested SCSS blocks. When an expansion includes a value, the caret lands immediately after the semicolon on the same line (`w100p` → `width: 100%;`). For an empty value, it stays before the semicolon (`w` → `width: ;`). It preserves existing semicolons on the current line and supports undo. Comments, strings, selectors, property values, interpolation, and multiple carets are excluded. Built-in Emmet remains available.

When exact expansion has no matches, completion falls back to fuzzy search over abbreviations and property/value names. For example, `widht` offers `width: ;`, `widht100p` offers `width: 100%;`, and `hfit` offers `height: fit-content;`. The popup marks these as **CrossEmmet · fuzzy**. Search accepts prefixes, ordered subsequences, and one typo or adjacent transposition after the first letter. It uses a cached catalog index, requires at least three letters, skips inputs longer than 48 characters, and returns at most eight results. Numeric values and units retain the usual validation. The explicit expansion action uses exact matches.

CrossEmmet explicitly supports the `.xcss` extension, including files with a custom language or plain-text file type. It checks declaration positions directly when CSS language support is unavailable, without registering or changing WebStorm's file type associations.

See the generated [abbreviation catalog](docs/abbreviations.md).

## CSS value completion

Type the first value of a declaration in CSS, SCSS, or XCSS. CrossEmmet supplements IDE suggestions with keywords, functions, and explicit units from the bundled vocabulary. For example, try `display: fl`, `background-image: lin`, or `width: 12r`. Accepting a function places the caret between its parentheses. Numeric values keep their typed magnitude and receive no automatic unit.

Properties without shortcuts work too. Try `field-sizing: co` or type `fieldsizingco` in an empty declaration slot for a fuzzy whole-declaration suggestion. These additional matches use the full property name and a value prefix. Existing exact shortcuts and the Expand action stay curated.

The vocabulary tracks specifications, including features that browsers may not implement yet. Suggestions cover possible first tokens only. Subsequent arguments, compound value validation, custom property definitions, and browser support checks are outside this catalog.

## Updating the WebRef vocabulary

The plugin reads a checked-in resource offline. Only maintainers updating the data need Node.js 24. From `tools/css-vocabulary`, run the following commands.

```sh
npm ci --ignore-scripts
npm run generate
npm run check
```

For upgrades, pin [@webref/css](https://github.com/w3c/webref/tree/main/packages/css) and a compatible [css-tree](https://github.com/csstree/csstree) version with `npm install --save-exact`. Review the coverage report for unresolved references and prose-only types. Commit the lockfile, generated `css-vocabulary.json`, and `WebRefShortcuts.kt` together. The latter contains only explicitly approved keyword groups so exact expansion works independently of the JSON resource. Run the Gradle tests to compare shortcuts against [the reference](docs/abbreviations.md). WebRef's [MIT license](src/main/resources/META-INF/webref-LICENSE.txt) is bundled with the plugin.

## Build and install

GitHub Actions builds and verifies the plugin on every push and pull request, and can also be run manually. Download the `crossemmet-plugin` artifact from a successful CI run; plugin artifacts are retained for 30 days. Failed runs upload test and verifier diagnostics for 14 days.

Requires JDK 25 and JetBrains CSS support. The initial compatibility target is WebStorm 2026.2.2 / platform 262; other CSS-enabled IDEs require verification before claiming support.

```powershell
./gradlew.bat test buildPlugin generateCatalog
# Use an installed SDK instead of downloading WebStorm:
./gradlew.bat test buildPlugin '-PidePath=C:/Program Files/JetBrains/WebStorm 2026.2.2'
./gradlew.bat verifyPlugin
# Local verification without Marketplace lookups (after dependencies are cached):
./gradlew.bat verifyPlugin '-PidePath=C:/Program Files/JetBrains/WebStorm 2026.2.2' --offline
```

On macOS/Linux, use `sh ./gradlew`. Install `build/distributions/CrossEmmet-0.3.0.zip` using Settings → Plugins → gear → Install Plugin from Disk, then restart if requested. For development, run `./gradlew.bat runIde`.

The bundled catalog is versioned in `PropertyCatalog`; update it and run `generateCatalog` to refresh the reference. The pure Kotlin engine has no IDE dependency. Editor fixture tests cover CSS/SCSS/XCSS insertion and completion; engine tests cover parsing, collisions, units, and catalog integrity.

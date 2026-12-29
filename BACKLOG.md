# BACKLOG — okay-teach

Can-wait work, each with why and what would promote it to the SPRINT.

- **Books in the page, further** (specs/solvers.md) — a PDF read by the page; formulas in LaTeX (`\frac{a}{b}`); a
  letter whose units cancel asked of the person instead of guessed; plans with conditions; rules (Datalog) as a kind of
  handler; `Study` writing the same language; the card tried on small models. Promote on the first book that needs one.
- **A model searching a book** (specs/solvers.md §6, 4 of 7 new questions) — a search should not spend a try; two amounts
  of the text for one thing should be said to the person. Measure on questions not seen yet, of another book.
- **The text side of a book, further** (specs/solvers.md §6) — ready vectors of the page's 0.6B for the passages (48.7 % in
  ten against 38.9 % for words, over all books of book-matrix), for questions that share no word with the text or are in
  another language; tables with the unit in the head of a column. Promote when searches by words fail people.
- **okay-desk's recipes into the tools** — self-play rounds with the gate (okay-desk FrameTrain, selfplay.sh), an
  epoch in tries (mlx-scala `Lora.epochTree`, 1.8× faster in okay-desk), two readers agreeing as the doubt
  (okay-desk frames §5). Promote after T1, when a second lesson needs them.
- **The adapter into a page in one step** — `Release` writing a competence directory (theory §8) and a page loading
  it (okay-llm's `OnQwen` + `Adapted` in the browser). Promote when okay-tax takes its trained reader.
- **Teach rules measured** — the 35B building Carroll's rules by choosing (`Teach rules 10 4 runs/carroll`)
  against its 0 of 16 writing freely (okay-study §4). Part of T5's evidence; can run any time the GPU is free.
- **The calibrated reader alone** — content-free scoring on the 192 untaught (T1 gives it as one of four).
- **L2** — a teacher improving the teacher's own space of operations (theory §7): a person's for now.
- **More engines** — constraints as a general solver; processes and states. Promote when a domain needs one and
  the teacher says `Uncovered` for it.
- **One base for all domains** — one reader with several adapters vs one adapter trained on many domains (okay-desk
  showed domains add without hurting each other). Decide after two or three lessons.

- **The bar's start**: the fixed sequence begins at ⌈1/ε⌉ answered; on 98 questions one early error stops it (the 40
  surest have 1 wrong, yet no bar at 5%). A larger calibration set apart (the teacher's questions held out?) or a
  stated ε of 10% for books.

- **A released competence of several adapters** (§7.8): the Release writes one adapter; a vote of 4 seeds gains 7.5
  first. Release the set and let the page read with all (cost: 4 readings a question). Measure on a phone first.

- **Distil the vote into one adapter** (after T24): the three adapter-387 read 151 together, one 145. Teach one adapter
  on the vote's soft readings (first 2/3, runner-up 1/3) of the teacher's questions rather than on their labels — needs
  a weighted loss in OnGpu.train. Worth it only if the page must stay one adapter.
  - Tried 2026-11-30 by drawn targets (§7.18): 92 of 192 — hard draws teach runner-ups as answers. Only a loss over
    the options' probabilities (mlx-scala Lora.Choice with a target distribution) is still worth a try.

- **A small writer, second try** (after T26, §7.19): teach Qwen3-4B on every 35B replies file (books via
  `BookLoop.load`, residence, tax, valid sets) with each reply cut to n lines, 3–4 epochs; measure as T26 (8 a
  language a rule, reader 2 epochs, the 192). Done when its questions teach a reader within 5 of the 35B's 144.

- **One reader-in-the-page, not three copies**: okay-invest's ReaderInPage → okay-tax's RuleReaderInPage →
  okay-migrant's AreaReaderInPage are one loader (model parts, adapter cache, progress, device) with another program
  read. Move it into okay-llm (qwen-browser: `ReaderInPage(model, adapter, cache)(program)`) and republish 0.1.0.

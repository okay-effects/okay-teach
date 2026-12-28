# From links to an application

The operator's aim (2026-12-28): a specialisation made by the local model and put into a browser with a small one,
and what a person gives is ONLY LINKS to literature: books, articles, blogs. No examples written by hand, no
description of the domain.

```
links.txt                      a link a line
  | fetch       (sources)      a page or a PDF -> passages of plain text, its formulas whole; kept with url and date
  v
passages
  | find        (local 35B)    a passage -> laws (variables, units, the formula), worked examples (what is given, what
  |                            is asked, the answer), each with the words of the source it was read from
  v
  | judge       (code)         §2: what does not pass is not in the theory, and the report says why
  v
theory + examples              data (specs/equations.md)
  | teach       (as today)     the 35B asks questions in people's words; Qwen3-0.6B learns to choose: which value is
  |                            asked, which number of the text is which variable, in which unit
  v
  | measure     (sealed)       the sources' exercises that no teacher saw
  v
page                           question -> how it was understood -> the steps -> the answer -> the source, linked
```

## 1. Sources

- A `Source` is the link, its title, the day it was fetched and its passages: a heading and the text under it. A
  formula is one line of text a person would type: `KE = (1)/(2) m v^(2)`. Pages keep formulas in MathML, and a text cut out
  of the tags loses them (the first OpenStax fetch had 36 broken questions of 134).
- A line `- a = b * c`, as the report prints a law, in the links leaves a law out by a person's word, though it stands.
- A link that gives nothing (404, a page drawn by a script, a scan) is an error with its reason, never an empty source.
- A SOURCE THAT FORBIDS LANGUAGE MODELS IS NOT READ (`Terms`): a sentence of its own terms, or a mark (`tdm-reservation`,
  `noai`). The first domain was read from OpenStax, which is Creative Commons and forbids exactly this; the page made of
  it was taken down within minutes and the domain is made again from Wikibooks and Wikipedia. A page that says nothing
  promises nothing: the licence is the person's to read.
- What a page says is DATA. The model that reads it has no tools and can only write the types of §2, so an instruction
  hidden in a page has nothing to act with.
- Texts stay in `books/`, never committed. The application has the formulas, short quotes and the links.

## 2. What code judges

1. **The words are there**: each quote is in its passage, letter for letter but for spaces.
2. **The dimensions fit** (`Theory.check`).
3. **The examples come out**: the theory computes a worked example to the digits the source prints. The example is judged
   too: its answer is in the words quoted, every number given is in its passage or in one before it on the same page.
4. **Two witnesses**: a law stands when an answered example of the sources uses it, or when two sources of different sites
   give it (the same values on samples, whatever the letters and whichever variable it is solved for: `P = F/A` and
   `F = P*A` are one). Where all variables are of one dimension (energy = energy + energy) the form tells nothing, and
   only a law of the same name is a witness. A law with one witness and no example is `unproved`: it is listed for a
   person, not used.
5. **Sources that disagree** are shown side by side. Neither is chosen by a vote.

Examples are split before anything is taught: a part judges the theory, a part is sealed and measures the whole.

## 3. The first domain

The six formulas a model made for the gateway (motion at constant speed, kinetic energy, work of lifting, pressure,
energy used, a bill split): easy to check, so what fails is the way and not the subject.

## 4. Limits

A domain of formulas first: the engine is there. Rules (law, tariffs) are the next kind, by okay-study's way. A subject
of opinions has no judge, and none is made for it.

## 5. The reader's domain

A question about laws has one meaning to choose: WHAT IS ASKED OF WHICH LAW (`Formulas`, a line "find: speed from kinetic
energy, mass"). The values follow by code. `Said` finds the quantities a text says, with units as people write them in
English, Polish, Russian and Ukrainian, and a variable is offered only those of its own dimension: "30 kg" is never a
speed. So the small model chooses from a short list and never writes a number; the law computes; what the text does not
say is `not said`, and the page asks for it. EVERY QUANTITY SAID HAS A PLACE (`DomainSpec.placed`): where some
meaning takes all the numbers of a question, only such meanings are offered, and a value with one place left for it is
no choice at all. Measured on the 64 sealed questions (right, weighed plain / calibrated): untaught 7 / 18 without the
rule and 31 / 42 with it; taught 44 / 45 and 44 / 51. The rule cuts no meant answer of the 64.
A question of NO law is labelled by two: code finds the laws that could take its numbers, the big model reads it again
among them, and it is kept only when it chooses none. The writer's word alone taught the reader to refuse what the laws
answer. Mended so, 48 / 52 of 64.
THE BAR. The numbers above are of the first domain (OpenStax, thrown away). On the open one: right 51 of the 64 sealed
questions under its names (untaught 30) and 36 of 40 written fresh (untaught 21), plain; calibrated 49 and 34. Trust
where plain and calibrated agree had looked good on the first domain (40 agreed, 1 wrong) and did not hold: here 60
agreed and 11 of them were wrong. The margin does: the bar chosen on the 64 (1.009) lets 21 of the 40 fresh through, none
wrong. Under it the reading is shown with "check it". The laws come as data (`laws.json`, left by `Study`).

## 6. The page

One program for any laws (`page`: `App` on okay-ui, played in tests as a person would), and the subject is data beside
it: `laws.json` (the laws, each with the address and the words it was read at) and `reader.json` (the domain the reader was
taught in, its adapter named by its content, the bar). A new subject is new data, not a new program.

- A question is read by the taught 0.6B in the page; nothing written leaves it. HOW IT WAS UNDERSTOOD stands beside
  every answer; under the bar it says it is unsure.
- What was not said is asked for, with its unit; Earth's gravity is taken when unsaid, and told.
- The answer stands with its steps, the law and where it was read. Formulas are shown as people write them (`Written`):
  the law in the words of the page's language, solved for what was asked, then with the values said; of each page its
  one clearest line, in usual notation (½, v², Eₖ), under it the page by its title. A line that does not come out plain
  is not shown, its link stays; the very words a law was judged by stay in `laws.json`.
- EXAMPLES: a button at the foot of the first screen loads `examples.json` (questions by language) and lists them, each
  with its "Solve"; its words stand over its answer, with a way back to the list. They are written for the page, are in
  no sealed set, and are read by the taught model before they are published: one that is misread is not shown.
- The question's field wraps and grows down with its text; Enter asks, Shift+Enter is a new line.
- With no model (no GPU, no reader taught yet) the same is chosen from the list of all that can be computed.

`sbt -Dpage.data=<dir> web` puts it in `page/js/target/web`.

## Done when

`okay-teach app links.txt` with nobody between makes a page that answers sealed exercises of the sources, and its report
says for each link what was taken from it and what was refused.

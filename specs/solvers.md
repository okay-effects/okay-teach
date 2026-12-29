# Solvers: what is left of a book once it is read

The operator's aim (2026-12-29): on the page, "read" a book or an article and learn it into a compact form that solvers
execute. The result is SOLVERS with plain names and an interface on effects, in a simple extensible language of solvers
and plans that a language model understands.

## 1. The idea: a solver is an effect of the language model

A program with effects asks for what it cannot do itself: it performs an operation, a handler answers, the program goes
on from the answer. Here the program is what a language model writes, or a person, and the operations are the solvers.

| effects | here |
|---|---|
| the program | the plan a model writes, a line at a time |
| an operation, its signature | a solver: its name, its values with their units |
| `perform` | a line `v <- speed(distance = 36 km, time = 2 h)` |
| the handler | how the solver answers: `by formula`, `by plan`, any other kind |
| resuming | the value is put after the line, and the model goes on writing |
| an effect nobody handles | a solver the book does not have: told before anything runs |

So the model never computes: it says what is to be computed and with what. A signature is all it is shown; how a
solver answers may change (a formula, a plan, a table, a person asked) and no program changes. A book read is a set
of operations together with their handlers.

## 2. The language

```
solver speed: how fast, from the way and the time
  v: m/s, the speed
  distance: m, the way gone
  time: s, how long it took
  by formula v = distance / time
  read "v = d / t" from https://en.wikipedia.org/wiki/Speed
  proved "36 km in 2 h is 5 m/s"

solver lost_energy: the energy a braking body loses
  mass: kg, its mass
  before: m/s, the speed before
  after: m/s, the speed after
  by plan
    a <- kinetic_energy(mass = mass, velocity = before)
    b <- kinetic_energy(mass = mass, velocity = after)
    give a - b
```

- **One solver, every direction.** A solver by formula relates its values: a call gives all but one, and the one left
  out is what comes back. The model has one name to know, not one a direction.
- **A program** is lines of three kinds: `name <- solver(value = …)` performs; `name = expression` computes; `give
  expression` is the answer. A value is a number with its unit (`72 km/h`), a name, an expression of them, or `ask`:
  the person is asked for it (an operation too).
- **`by <kind>`** is where the language grows: a kind is a word, a reader of its lines, a check, and an answer as a
  program over the same effect (`Kind`). `formula` and `plan` are two of them, registered as any other is.
- **Checked before it runs**: each name is known, each solver is in the book, each value has the dimension its place
  has, one value is left to find. A refusal says the line and what was expected, so that a model can mend it.
- The text is also how a book is kept: on the device, in a file, in a message.

## 3. Reading in the page

With no big model: nothing is uploaded and a phone does it.

```
a link of Wikimedia, a file, a pasted text
  | passages                    as `sources` reads them; formulas from MathML
  | formulas (code)             every `a = b` that is an expression; `m v^(2)`, `ρgh`, "distance / time"
  | what a letter means (code)  the text's own words ("m is the mass", "force F"), of a list of quantities with units
  | the dimensions              of the meanings a letter may have, those under which both sides agree
  v
judged    PROVED   values the text itself says come out by it, to the digits printed
          FITS     the dimensions agree and nothing more is known: shown apart, "check it"
          refused  the rest, with the reason
```

- A letter that keeps two meanings of different units is not guessed: the formula is refused and the reason says
  between what. Work or energy, speed or velocity are computed alike, and the likelier name is taken.
- The indices 1 and 2 are the first and the last only where one is taken from the other; in a sum they are two bodies.
- Numbers with no unit prove nothing: years and pages add up by chance (a page on profit "proved" 2006 - 39 = 1967).
- One HTML reading serves the program and the page (`Html`): jsoup or the browser gives the tree.

The page (`Books`): a link of Wikimedia is fetched from its REST address, which any page may read; most other sites do
not allow it, and then the text is pasted or chosen as a file. What is read is kept on the device as text in the
language. A book is used in four ways: a solver by hand, a question in one's own words (the taught reader, over laws it
was never taught, so always marked as unsure), a program, and the card for any language model. A text already in the
language is taken as it is, once it is checked.

The big model's way (`Study`, specs/links.md) stays for what this cannot read.

## 4. Limits

What becomes a solver is what a book says as formulas. Prose, opinions, proofs and rules in words are not learned:
their text is searched (§6), and nothing is concluded from it. A PDF is read by `Study`, not by the page.
Formulas in LaTeX are not read.

A law that FITS may still be misnamed, as units cannot tell everything: in a ratio they cancel, so "Ideal gas law"
gives `p_1 / p_2` as momenta (that article writes pressure `P`, and `p` for momentum). It is why such laws are shown
apart, beside the words they were read from.

## 5. Measured

2026-12-29. **Reading by code** (`LearnText`), under a second a text:

| texts | solvers | proved | misnamed, by a person's look |
|---|---|---|---|
| the 12 of `books/formulas-open` (the rules were made on them) | 50 | 5 | 1: `work = force * (height - change_in_height)` |
| 15 Wikipedia articles (en, ru, pl, uk) | 43 | 2 | 3: two gas laws (`p`), a stagnation pressure called initial |

- All 11 laws the page has from the 35B are among the first row's, with no model asked.
- The articles are not a sealed set: four general rules were mended after the first eleven were seen.
- "Immanuel Kant" gives none, as it should.

**A model as the program** (`AskBook books/solvers/work.solvers books/solvers/work.questions`): the local 35B, which had
seen only the card, answered 14 of 14 in 36 s: eight by one solver, one of them solved for another value; two by a chain
of two; two computed on from an answer; no solver for resistance: `none`; a distance not said: `ask`. The questions
were written before it was asked, but they are few and plain, and the smaller models were not tried.

**In the page** (Chrome): an article in 1.2–1.7 s with its download, a file of 35 KB in 0.7 s. The taught 0.6B read
one Russian question about a book it had never seen, rightly.

## 6. The text as a matrix, beside the solvers

The operator's word (2026-12-29): a book is indexed mechanically, as a matrix, not by a model; and the solvers are used
together with the matrix. So a book has two sides (`Shelf`), and neither does the work of the other:

```
            the text                                   its formulas
  passages × words, counted (`Index`)          solvers with values and units (`Solvers`)
             |                                              |
             +-- a question: its passages, each with the solvers read in it
             +-- a question: the solvers it is about        (words + the passages they were read in + units)
             +-- a value that is missing: what the text says it is, by the value's unit, with its sentence
             v                                              v
            it finds and proposes                    they compute
```

- **`Index`**: BM25 over passages of about 700 letters, words cut to their beginnings (`давление`, `давления`). A second
  matrix, words by words (PPMI, pressed by SVD to 50 numbers), tells which words keep company in this text.
- **The solvers of a question** (`Shelf.near`): their own words, the passages they were read in, and the units: a solver
  that has no place for `5 kg` and `3 m/s` is not what a question with them is about. The last is what a matrix cannot
  know and a solver does.
- **What the text says a value is** (`Shelf.told`): amounts of the value's unit in sentences with a word of the value's.
  A row of a table is said whole with its caption, where the unit stands: "Плотность жидкостей, кг/м³" and
  "Бензин | 710" give 710 кг/м³. It is offered with its sentence; the person takes it or not.
- **In the language** a search is one more operation of the same effect: `find "density of petrol"`. A model is shown the
  headings of the text, so it knows what to look for and in which language. What comes back
  stands under the line as remarks, the passages' sentences and the signatures of the solvers read there. A model stops
  at it, reads, and goes on. An amount that is neither in the question nor in what was found is refused: a model's
  memory is no source (small whole numbers pass: they may have been said in words).
- **In the page** a question about a book is answered at once by both sides with no model; from there a solver is
  used by hand (the question's amounts stand in their places already), or the page's model reads the question, or all of
  it is copied for any chat. A text with no formula is kept too, to be searched. Texts are kept in the browser's cache.

**Measured** (2026-12-29):

| finding a passage, by its words | first | in ten |
|---|---|---|
| 113 questions in own words, English, three books: words as written | 20.4 % | 48.7 % |
| the same, beginnings of words | 22.1 % | 47.8 % |
| the same, the pressed matrix alone | 11.5 % | 23.9 % |
| 369 halves of Russian paragraphs, five articles: words as written | 27.1 % | 60.2 % |
| the same, beginnings of words | 29.3 % | 67.5 % |
| the same, with half a share of the pressed matrix | 28.2 % | 65.6 % |

Beginnings help Russian (+7.3 points in ten, interval 3.3 to 11.1) and leave English as it was. The pressed matrix does
not help to find, alone or added, so it only tells related words.

| the solver of a question (52 of the sealed 64, 8 solvers, four languages) | first | in three |
|---|---|---|
| its own words | 30 | 40 |
| and the passages it was read in | 30 | 42 |
| and the units of what the question says | 40 | 48 |

(`Shortlist`.) The rule of units was added after the first two rows were seen; no weight was fitted. It proposes: it is
no replacement of the taught reader, which also says which value is asked.

**A model with the text beside it** (`AskBook density.solvers <questions> density.txt`; the local 35B, one solver, the
Russian article on density; one run each, on a gateway busy with other work):

| | right | wrong | no answer where there is one |
|---|---|---|---|
| 8 questions, no text | 3 | 1 | 4 |
| the same with the text, amounts of memory refused | 6 | 0 | 2 |
| the same after two mends made on them | 7 | 1 | 0 |
| 7 new questions, written after the mends | 4 | 0 | 3 |

- The mends: a search is not repeated, and a found amount may be written in other units (0,15 г/см³ is 150 kg/m^3).
- The wrong one of the third row: the article gives mercury twice, 13600 among liquids (expected) and 13530 among metals
  (taken). Nothing tells the person that the text says two things.
- The three of the last row had the density in what was found: the four tries went on searches, or on asking a person.
- With no text, one right answer of the three (petrol) used an amount from the model's memory.

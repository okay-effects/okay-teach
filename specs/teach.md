# okay-teach — the tools (the theory they serve: specs/theory.md)

The problems it answers (okay-tax specs/tax.md §6, okay-study specs/study.md §4, okay-desk specs/frames.md):

- a small model does not understand a new domain's questions untaught: Qwen3-0.6B chose the right tax rule for 16
  of 192 held-out questions, mostly the first listed (`scale` 114 times); 4B 89; the word search 134;
- the local 35B does not write Datalog rules from a book: 0 of 16 held out, twice; a Claude agent under the same
  protocol 16 of 16;
- every reader so far was taught by hand, each its own way (okay-invest ReaderTrain, okay-desk FrameTrain).

## 1. A domain

`Domain[D, T]`: a space of meanings (okay-frames `Space[D, T]`), the reader's system prompt, the user's words for a
text, each choice written as a line of the answer, the languages. One definition for the reading, the teacher's
questions, the training examples and the laws. `Case(language, text, meant)`: a text and its meaning.

## 2. The reader, calibrated

`Reader.read`: okay-frames' `Reading` over the domain's space, each hole's options as lines scored after the prompt
and the lines before (okay-llm `Read.score`), a hole of one option taken with no forward. `Scoring.ContentFree`
(Zhao et al. 2021): each option's score less its score after a text with no content ("N/A") — what a model prefers
for itself (the first listed, the short, the fluent) taken away, what the text adds kept. The law
(`TeachSuite`): a model that prefers the first option reads it plainly whatever the text, and reads what the text
names once calibrated.

## 3. The teacher's questions, filtered by the laws

`Teacher.write`: for a meaning in its canonical words, a teacher (any model behind okay-llm's `Llm`) writes n
questions a language; a question is kept only when the space offers its meaning for it step by step
(okay-frames `Laws.reach`) — a question that drops a number the meaning needs is refused. The kept are training
cases; held-out questions are never written here.

## 4. The bar

`Bar.choose`: readings of calibration texts (margin, right); bars from the strictest down, kept while the wrong
among the answered stay within ε by (wrong + 1) / (answered + 1) ≤ ε, the sequence beginning where 1 / ε are
answered (fixed-sequence testing, Learn then Test). A fixed sequence stops at its first failure: trying lower bars
after it would choose the bar by the data. Valid for texts like the calibration's only.

## 5. A big model writes by choosing

`Choose.read`: any space read by a model that only generates — each hole a numbered question, the answer a
number parsed strictly; the pick scores 1 (margin 1), an answer that is no option 0 (a doubt). `RuleSpace`: a
Datalog rule (okay-datalog) as holes — the head, its arguments, the body's length, each literal's kind, predicate
and arguments — over a `Vocabulary` (predicates with arities, constants, the variables X, Y, Z …); only a safe rule
closes; the words the rule's text, its variables renamed in order (`canonical`). `RuleTeacher.teach`: (1) the
teacher declares the predicates it needs ("predicate: name/arity — meaning") and lists the rules wanted in plain
words; (2) each built by `Choose` in `RuleSpace` over the vocabulary grown by those predicates; (3) the program
judged on the book's exercises, what failed told back; rounds until all pass, the best kept.

`CarrollRules` (module `domains`): Carroll's soriteses (okay-study) — the reading forms the reference teacher wrote
kept, only the rules taught; the judge the training exercises (10), the measure the held out (16). Fair by its
laws: every reference rule is reached by choosing, and the judge passes the reference 10 of 10 and 16 of 16.

## 6. On Apple's GPU, and the command

`OnGpu` (module `mlx`): the reader on okay-llm's Qwen3 forward on MLX (the page's forward, so the numbers are the
page's), with an adapter or none; `train`, a LoRA on a domain's cases (rank 16, every projection, lr 2e-4, the
prompt not learned), saved for mlx-scala and for the page; `read`, the measure and its bar.

`Teach` (module `domains`): `write`, `train`, `read` over a named domain — the first `tax-rules` (okay-tax's rules,
one hole, a line "rule: <English title>"); and `rules <train> <rounds> <out>` for Carroll's rules.

## 7. Not yet measured

Everything above is built and its laws pass; the numbers come next: the calibrated reader on okay-tax's 192
held-out questions; the teacher's questions and a LoRA, against the word search's 134; the 35B building Carroll's
rules by choosing, against its 0 of 16.

### 7.1 The first lesson, okay-tax's rules (T1, 2026-11-27)

`Teach all tax-rules 8 2 ../okay-tax/data/heldout.tsv` (13:04–13:28, one GPU lock): the 35B asked for 8 questions a
language for each of 25 rules (800) wrote 359, all reached (refused 0); kept per rule from 4 to 32. A LoRA (rank 16,
2 epochs, loss 0.0988 → 0.0140, 216 s). The 192 sealed questions, right first:

| reader | right of 192 | en / pl / ru / uk (of 48) | bar at ε 0.05 |
|---|---|---|---|
| untaught, plain | 14 | 4 / 3 / 4 / 3 | none holds |
| untaught, calibrated | 16 | 5 / 2 / 3 / 6 | none holds |
| **taught, plain** | **116** | 32 / 25 / 30 / 29 | none holds |
| taught, calibrated | 90 | 24 / 20 / 23 / 23 | none holds |
| (the word search, okay-tax §6.1) | 134 | 29 / 29 / 39 / 37 | — |

Teaching works (14 → 116 from 359 teacher questions) but does not yet beat the search; content-free calibration
helps an untaught reader a little and hurts a taught one (the taught reader's preferences ARE what the text adds);
no bar keeps wrong at 5% (the margin does not separate right from wrong well enough yet). Diagnosis (theory §4):
the corpus is thin and uneven (F4: 359 of 800, 4 for some rules) — the teacher's undersupply (F7) first.

### 7.2 The second lesson: the teacher asked as people ask (T10, 2026-11-27)

T1's questions were few (one a language for many rules) and quoted the answer ("the full rate starting at 5,652 zł
(including 1,926.76 zł …)"). Repaired in the tool, not the model (6a4b118): `Domain.about` tells the teacher the
answer as its own, never to be quoted; the task asks for messages of a person who does not know the answer, one
language a call. `Teach lesson tax-rules 8 2 ../okay-tax/data/heldout.tsv runs/tax-rules-2` (13:31–13:48):

| | lesson 1 | lesson 2 |
|---|---|---|
| the teacher's questions kept | 359 of 800 (4–32 a rule) | **768** (32 every rule) |
| training (LoRA r16, 2 epochs) | loss → 0.0140 | loss 0.1884 → 0.0761 |
| untaught, plain / calibrated | 14 / 16 | 14 / 16 |
| **taught, plain** | 116 | **141** (en 35, pl 34, ru 36, uk 36 of 48) |
| taught, calibrated | 90 | 122 |
| the bar at ε 0.05 | none holds | **0.421: answered 71 of 192, wrong 2** |
| the word search | 134 | 134 |

The gate passed: the competence was released (`runs/tax-rules-2/competence/`). The taught 0.6B beats the search
(141 against 134) and, above its bar, answers 37% of the questions with 2 wrong. Caveat (theory L2): the bar was
chosen on the same 192 it is reported on — its ε is not yet validated; a calibration set apart is the next step.

### 7.3 The bar validated on a set apart (T11, 2026-11-27)

okay-tax's 192 split by a rule fixed before any look: of each rule's two questions in a language, the first
calibrates, the second reports (`data/tax-rules.calibration.tsv`, `data/tax-rules.report.tsv`, 96 each). Lesson 2's
adapter, `Teach calibrate`:

| set | right | the bar (ε 0.05, chosen on calibration) | answered | wrong among answered |
|---|---|---|---|---|
| calibration (96) | 79 | 0.484 | 28 | 0 |
| **report (96)** | 62 | 0.484 | **30** | **0** |

Above the bar the reader answered 30 of the 96 questions it had never been calibrated on, all right; below it, it
asks. 30 is few: "0 wrong of 30" bounds the true rate only loosely (one-sided 95%: under ~10%); more sealed questions
tighten it. The method holds: the bar is the calibration's, the number the report's.

### 7.4 The skill's check, and the baseline every lesson now beats (T12, 2026-11-27)

A fresh agent given only `skills/teach-a-model/SKILL.md` and a new domain (which Polish residence or work document a
question is about, 7 meanings) wrote the spec and 56 sealed questions and ran the lesson end to end in ~3 minutes
(`examples/residence.*`, `data/traces/residence.jsonl`): 224 teacher questions (32 each), untaught 19, taught 49 of
56, the bar answering 24 with 0 wrong, released. Its eleven findings were repaired in the tools and the skill
(SPRINT T12); the largest: the gate had no baseline. Both lessons re-measured with the baseline (L7: a word search
learned from the teacher's training questions, never seeing the sealed set):

| domain | untaught | baseline (words) | taught | released |
|---|---|---|---|---|
| residence documents (56) | 19 | 22 | **49** | yes |
| okay-tax's rules (192) | 14 | 115 | **141** | yes |

(okay-tax's hand-written search scored 134; the agent's own word search 54 of 56 was written from memory of the
sealed questions — tuned on them, worth nothing: why law 6 forbids it.)

### 7.5 The book loop, measured (T13, T15; 2026-11-27)

OpenStax College Physics 2e chapter 2 (8 sections), the book's own 134 questions sealed; right first:

| run | driver | the teacher's questions | epochs | untaught | baseline | taught | released |
|---|---|---|---|---|---|---|---|
| a | the 35B | 4 a section (32) | 1 | 44 | 53 | 50 | no |
| b | the 35B | 4 a section (32) | 1 | 44 | 43 | 57 | yes |
| control | fixed | 8 a section (64) | 2 | 44 | 39 | 49 | yes |
| c | the 35B | 4, then 16 a passage (176 → 880 → …) | 1 | 44 | 59 | 55 → 58 | no (budget) |
| **d** | fixed | **8 a passage (352)** | **2** | 44 | 52 | **80** (bar: 23, 0 wrong) | **yes** |
| **e** | **the 35B** | 4 a passage (176) | 2 | 44 | 59 | **96** (72%) | **yes** |

With the space repaired, the 35B's own run (e) is the best: 96 of 134 with half the fixed policy's questions. Its
errors fall into one general section (2.5, Motion Equations: from 2.4 nine times, 2.8 seven, 2.3 five) — the
meanings overlap (theory §4, F1): the next step answers with the two likeliest sections when unsure.

Passages (T15: a section cut into ~2000-character pieces, questions as a student and the book's exercises ask) and
two epochs lift the reader from ~50 to 80 of 134; more questions at one epoch do not (880 → 58). The teacher's space
was repaired from runs a and c: asking again after a failed gate, once an adapter; epochs 2 or 3.

### 7.6 Two readings, and a broken sealed set found (T16; 2026-11-27)

Run e's errors seemed to fall into one general section, 2.5 (Motion Equations), from its neighbours, so the reader
now reads twice (`Reader.readTwo`). The first reading is the best one. The second takes the runner-up at the least
sure choice, then reads the holes after it again. A measure counts both: right first, and right among the first two;
the baseline counts its own first two (`Baseline.ranked`). `okay-teach measure` re-measures an adapter already made
(12 s) and writes each reading's margin, outcome and labels — no text — to `margins.<what>.tsv`.

Those margins showed confident errors with equal margins (four at 0.3101). The cause was the SEALED SET, not the
reader: the fetch script took a formula's MathML lines ("1", ".", "80 m /s") for new numbered questions, so 36 of the
134 were fragments or duplicates, 20 of them under 2.5. Fixed (`scripts/fetch-openstax-chapter.zsh`: a number starts
a question only when it is the next expected one; the formula glued back): the chapter has 98 whole questions.
Run e's adapter on them:

| reader on the book's 98 whole questions | right first | right among the first two |
|---|---|---|
| run e's adapter (taught, plain) | **74 (76%)** | **87 (89%)** |
| the word search (baseline) | 57 | 72 |

The most confused are now small and spread (2.3 read as 2.2 four times, as 2.5 three). The margins now separate:
the 40 surest readings have 1 wrong. No bar holds at ε 5% only because that one error falls among the first 20, where
the fixed sequence begins (`Bar.choose`; `Bar.pair` likewise); at ε 10% the bar holds. Runs a–e (§7.5) were measured
on the 134; their order stands, their numbers are on that set. Lesson for the teacher (theory §4): when a measure
surprises, diagnose the measuring set (F4 Corpus) before the reader.

Run f (2026-11-27 17:19, commit 1568505, `okay-teach book books/openstax-cp2e-ch2.txt runs/openstax-ch2-f model` in a
pinned worktree): the 35B drove the loop again on the 98 whole questions. It chose the same operations (measure
untaught 24, ask 4 a passage = 176, train 2 epochs, baseline 57, measure taught **74**, in two 87, release). Every
number equals run e's adapter re-measured: the loop is reproducible end to end (the teacher's seeds, the training
seed, a greedy driver). Run-to-run spread therefore needs other seeds on purpose (BACKLOG).

### 7.7 The spread over seeds (2026-11-27, commit 42a1809)

`OKAY_TEACH_SEED=<n> okay-teach book books/openstax-cp2e-ch2.txt runs/openstax-ch2-s<n> model` (pinned worktree; the
seed changes the teacher's questions and the LoRA's start). The 35B chose the same operations every time (ask 4 a
passage = 176, train 2 epochs, release). On the 98 whole questions:

| seed | taught first | taught in two | baseline first | baseline in two | bar at ε 5% |
|---|---|---|---|---|---|
| 0 (run f) | 74 | 87 | 57 | 72 | none |
| 1 | 72 | 85 | 50 | 70 | one at 0.378: 23 answered, 0 wrong (pair: +11 in two, 0 wrong) |
| 2 | 68 | 86 | 45 | 64 | none |
| 3 | 72 | 89 | 57 | 74 | pair only: 43 answered with two, 1 wrong |
| **mean** | **71.5 (73%)** | **86.8 (89%)** | 52.3 | 70 | |

The taught reader beats the baseline by 15 to 23 on every seed, and the in-two count barely moves (85–89): it is the
number to rely on. The first-answer count moves by ±3. The bar is the unstable part: on two seeds of four it holds
nothing at 5%. One answer with a guarantee needs a bigger calibration set than 98 (BACKLOG, the bar's start).

### 7.8 Readers voting (2026-11-27)

The four adapters of §7.7 read the same 98 questions and vote (`Vote.of`: two votes for a reader's best reading,
one for its runner-up). `okay-teach measure books/openstax-cp2e-ch2.txt - <a1>,<a2>,<a3>,<a4> <cases.jsonl>`:

| | right first | right in two |
|---|---|---|
| each adapter alone | 68–74 (mean 71.5) | 85–89 |
| **the four voting** | **79 (81%)** | **90 (92%)** |

Four LoRAs on one base cost four readings a question (the base's weights shared; on the phone the adapters are a few
MB each). Agreement is no bar: all four agreed on 53 questions and 5 of those were wrong. They learn the same
mistakes from the same teacher and the same labels, so the vote raises accuracy without bounding the error.

### 7.9 A second book chapter: the loop unchanged (2026-11-27, commit 4a29167)

`scripts/fetch-openstax-chapter.zsh 3 <the five slugs>` (two-dimensional kinematics: 5 sections, 92 whole
questions; 3.1 prints none), then `okay-teach book books/openstax-cp2e-ch3.txt runs/openstax-ch3 model`, nothing
tuned for it. The 35B chose as on chapter 2 (ask 4 a passage = 124, train 2 epochs, release):

| reader on chapter 3's 92 | right first | right in two | bar at ε 5% |
|---|---|---|---|
| untaught | 5 | 20 | none |
| the word search (baseline) | 60 | 81 | — |
| **taught** | **71 (77%)** | **87 (95%)** | **0.349: 22 answered, 0 wrong** |

The confusions are the book's own overlap: 3.3 (vectors, analytical methods) read as 3.2 (graphical methods) 12 times,
3.5 as 3.4 four. The baseline is stronger here (the sections' words differ more), and the taught reader still beats
it by 11 first and 6 in two.

### 7.10 Contrast questions: a negative result (T17; 2026-11-27)

`okay-teach contrast <book.txt> <run>`: the run's adapter reads questions the teacher writes apart (2 a passage,
never trained on, never the sealed set); its confused pairs there get contrast questions ("easily taken for B, yet
about A"), a control gets as many plain questions of the same meanings; both retrained (2 epochs), read on the
sealed set. Right first, of chapter 2's 98 and chapter 3's 92:

| | ch. 2 | ch. 3 |
|---|---|---|
| before (run f; ch. 3 run) | 74 | 71 |
| contrast, one side of each pair | 78 | 39 |
| control, one side | 70 | 60 |
| contrast, both sides (pairs seen ≥ 2) | 54 | 49 |
| control, both sides | 64 | 63 |

Training noise was checked on chapter 3. The base 124 questions with other LoRA seeds give 71, 65, 66. The
both-sides control with other seeds gives 63, 58, 55. More questions of the confused meanings lower the reader by
about 8 on average, and contrast questions lower it more. Its readings drift toward the meanings that got questions:
3.5 is read 49–52 times where it is meant 25. The one gain (+4 on ch. 2) is within the spread.

What the seeds show instead: the reader cannot split 3.2 from 3.3 (vector addition, graphical vs analytical). It gives
the whole pair to one side, and which side depends on the seed: 3.2 read 4 times, then 34 times. Right in two stays
86–90. Such a pair is one meaning for this reader at this size. The remedy is the answer in two (§7.6), or merging
the pair in the space (F1), not more questions (F4). Contrast stays an experiment step and is not a Lesson operation.
The gate would have refused every one of these adapters.

Merging the pair, counted from the same readings without retraining: with 3.2 and 3.3 one meaning ("vector addition",
both sections shown), the three chapter 3 adapters are right 83, 82 and 81 of 92 first (89%). Unmerged they score
71, 65 and 66. The spread across seeds falls from 6 to 2. This is the repair to build (SPRINT T18).

### 7.11 The pair merged, trained (T18; 2026-11-27)

`okay-teach merge books/openstax-cp2e-ch3.txt 3.2 3.3 books/openstax-cp2e-ch3-m.txt <cases> <merged cases>` (a repair
of the space as data: a new book file, the teacher's 124 questions relabelled), then `train` with LoRA seeds 0–2 and
`measure`. Chapter 3's 92, right first:

| reader | seed 0 | seed 1 | seed 2 | mean | three voting |
|---|---|---|---|---|---|
| unmerged | 71 | 65 | 66 | 67.3 | 74 |
| unmerged, balanced (`OKAY_TEACH_BALANCE=1`) | 55 | 70 | 56 | 60.3 | — |
| **merged** | 60 | 82 | 83 | 75.0 | **83 (90%)** |
| merged, balanced | 72 | 68 | 82 | 74.0 | — |

1. Merging raises the mean by 8 and the vote by 9.
2. One adapter alone swings by ±10 between seeds: seed 0 merged read 22 of 3.5's questions as the merged section. The
   vote removes most of that swing.
3. Balancing (each meaning cut to the median) does not help. It throws away questions.
4. With the pair merged, agreement can be trusted. All three agreed on 55 questions and were wrong on 1 (unmerged: 49
   agreed, 4 wrong; ch. 2's four: 53, 5 wrong). The inseparable pair was where the agreeing errors came from.

The best reader of this chapter is the repaired space read by a vote of three seeds: 83 of 92 first. Where all agree
it answers 55 with 1 wrong.

### 7.12 The repairs chosen by the teacher (T19; 2026-11-27)

The Lesson gained three operations. `Check` reads questions the teacher writes apart (`valid.jsonl`, 2 a passage,
never trained on) and finds inseparable pairs (`Checked.pairs`). `Merge(a, b)` is a repair of the space; the book
loop merges two sections. `Train(epochs, seeds)` trains several adapters, which are read as a vote. A new law: **L8,
a reader is released only once checked on questions apart.** Without L8 the 35B released chapter 3 at 71 and never
looked (run t19-ch3).

Under L8, with the 35B driving (`okay-teach book … model`, runs t19b):

- **ch. 3**: measure → ask 124 → train → baseline 60 → taught 71 → **check: 3.2 and 3.3 inseparable (13 of the
  questions apart)** → **merge** → untaught again → train → taught **73** (in two 83, bar 26 answered, 0 wrong) →
  baseline 64 → check: no pair left → release.
- **ch. 2**: taught 74 → check: no inseparable pair → release 74. Nothing was merged where nothing needed it.

The teacher found and repaired the pair itself, from questions apart only. It did not choose several seeds; the state
now says what a vote of three gave (runs t19c).

Then the state said what a vote of three seeds gave (commit e9de33e; runs t19c, t19d, the 35B driving, every number on
the book's own questions):

| chapter | the teacher's path | taught (one adapter) | released | baseline |
|---|---|---|---|---|
| 2 (98) | check: no pair → 3 seeds | 74 | **79 (81%)**, vote of 3 | 57 |
| 3 (92) | check: 3.2/3.3 → merge → train → check: none → 3 seeds | 71 → 73 merged | **83 (90%)**, merged, vote of 3 | 64 |
| 4 (82) | 3 seeds → check: no pair | 27 | **39 (48%)**, vote of 3 | 35 |
| 5 (61) | check: no pair → 3 seeds | 56 | **58 (95%)**, vote of 3 | 51 |

The teacher repaired the space only where the check found a pair (chapter 3) and asked for a vote everywhere.
Chapter 3 meets T19's mark (≥ 80 of 92) with no person in the loop.

Chapter 4 (Newton's laws) was the weak one. One adapter was below the word search (27 against 35), and the vote
cleared it by only 4. The cause was the corpus size (F4), not the questions' kind. With the fixed policy asking 8 a
passage, more questions kept helping: 160 gave 27, 320 gave 35, 640 gave 44 of 82 (47 calibrated). Three seeds on
the 640 voted **50 of 82** (in two 65). On chapters 2 and 3 more questions had stopped helping. The 35B had released at
160 because asking more was allowed only after a failed gate. Now it is allowed once an adapter is measured, and the
state quotes these numbers (SPRINT T20).

A bug was found on the way: a merge relabelled the questions apart in place, so a run that copied them checked
merged labels against an unmerged space and found no pair. Fixed: `valid.m<k>.jsonl`.

### 7.13 Asking more, and L7 clearly (T20; 2026-11-28)

Two changes. Asking more is allowed once an adapter is measured, even when the gate passes. L7 now says *clearly*: a
release must beat the baseline by more than chance (`Lesson.clearly`, a one-sided two-proportion z-test, z ≥ 1.645).
Chapter 4's first vote, 39 against the word search's 35 of 82, passed the bare gate (z ≈ 0.9). The hint alone did not
move the 35B: with asking allowed and the numbers quoted, it still released 39 (run t20-ch4-model). Under L7-clearly
(run t20b-ch4) it chose, by itself:

| questions | three seeds voting | baseline | questions apart (check) |
|---|---|---|---|
| 160 | 39 | 35 | 51 of 80 |
| 800 (ask 16) | 40 | 32 | 62 of 80 |
| 1440 (ask 16) | **48 (59%)**, in two 62 | 36 | 70 of 80 → **released** (z ≈ 1.9) |

The fixed policy's 640 questions voted 50. The spread over seeds is ±3, so 48 and 50 are the same result. Every
earlier release passes L7-clearly: chapter 5's 58 against 51 of 61 has z ≈ 2.0; the others pass by far.

Re-run under the final rules (runs t20c, 2026-11-28 07:28–07:36), the 35B driving: chapter 2 → vote 79 of 98,
chapter 3 → check, merge, vote 83 of 92, chapter 5 → vote 58 of 61. The paths and numbers are the same as before:
the new laws cost the other chapters nothing.

### 7.14 A small teacher (T7; 2026-11-28)

The teacher's choice is a space: the state Σ in words, the actions the laws allow, one taken. `ChoiceDomain` writes it
as a domain, so the small teacher is a reader taught by okay-teach itself. Every decision of a driven lesson is
written to `decisions.jsonl` (state, allowed, chosen, by). The 35B re-drove chapters 2–5 from cached files (an ask
reuses `cases.<k>-n<n>.jsonl`), the same paths and numbers as §7.12–7.13: 62 decisions.

Qwen3-0.6B + LoRA, 3 epochs on chapters 2–4's 51 decisions (`okay-teach teacher-train`), then
`teacher-measure` on chapter 5's 11, which were held out. Agreement with the 35B:

| chooser | held-out ch. 5 | trained on (ch. 2–4) |
|---|---|---|
| untaught 0.6B | 1 of 11 | — |
| the first allowed action | 2 of 11 | 7 of 51 |
| **taught 0.6B** | **10 of 11** | 47 of 51 |

Its one miss on chapter 5 was "check" where the 35B chose "train with 3 seeds". Both are allowed, and both end in
the same release. The next step is a real lesson on a new chapter (6) driven by the small teacher, against the 35B
driving the same chapter with the same questions.

The real lesson: the small teacher (`teacher-b`, trained on all 62 decisions of chapters 2–5) drove chapter 6, which
was new (OpenStax 6, circular motion and gravitation: 6 sections, 74 questions; `okay-teach book … small:<adapter>`).
Then the 35B drove the same chapter with the same questions. The questions are written by the 35B in both runs;
only the driving differs.

| driver | path | released | baseline |
|---|---|---|---|
| **small teacher (0.6B)** | measure → ask 4 → train → taught 34 → baseline 36 → 3 seeds → 46 → check: no pair → release | **46 of 74 (62%)**, in two 59 | 36 |
| the 35B | the same, with two measures in the other order | 46 of 74 | 36 |

A 0.6B model taught by okay-teach on the 35B's decisions ran a whole lesson on a chapter it never saw, and made the
35B's choices. This is the recursion of theory §7: a model taught by the toolkit teaches another model through it.
What still needs the 35B: writing the questions (`Ask`). The small teacher only drives.

### 7.15 Small question writers, untrained (T21; 2026-11-28)

No 35B anywhere: Qwen3-4B or Qwen3-1.7B, untrained, writes the questions (`TEACHER_MODEL` on okay-mlx :8090), and the
small teacher-b drives (`runs/t21.zsh`). Right first of the book's own questions, three seeds voting; the 35B-written
runs of §7.12–7.14 for comparison:

| chapter | 35B writes (vote) | 4B writes (vote) | 1.7B writes (vote) | baselines (35B / 4B / 1.7B) |
|---|---|---|---|---|
| 3 (92) | 74 unmerged, 83 merged | 71 | 56 | 60 / 65 / 51 |
| 5 (61) | 58 | 54 | 52 | 51 / 50 / 49 |
| 6 (74) | 46 | 49 | **49, released** | 36 / 45 / 36 |

1. **A 4B writer teaches a reader nearly as well as the 35B** (71 vs 74, 54 vs 58, 49 vs 46). The 1.7B does so on
   chapter 6 but falls behind on chapter 3.
2. **The small writers' questions also teach the word search.** They are closer to the book's words (4B's baseline
   on chapter 3 is 65 against the 35B's 60). So the reader's lead over the baseline shrinks, and L7-clearly refuses
   five of the six. Only 1.7B on chapter 6 was released (49 vs 36). Refusing them is right by L7: what such a reader
   learned, a word count mostly has too.
3. **The small teacher then stopped instead of asking for more questions.** Its 62 training decisions hold only two
   "ask more" steps (chapter 4), and it never checked before stopping. Its policy is the 35B's typical path; the
   rarer branch was not learned.

Next: more "ask more" decisions in the teacher's data (lessons that fail the gate first: the small writers' own runs
driven by the 35B), and a writer taught on the 35B's questions (T21 as planned).

Then the teacher's data was widened. The 35B drove the 4B-written lessons too (runs t21x). Those lessons fail the gate
first, so they hold the rarer branches: ask 16 more, merge, check again. Five of them stopped at the budget of 20,
one step short of a release that passed, so a book lesson now has 30 operations. `teacher-c` was trained on all 131
decisions (the 35B on chapters 2–6, both writers). Then the loop ran with **no 35B at all**: the 4B writes, the 0.6B
teacher-c drives, the 0.6B reader learns (runs t21y):

| chapter | the small teacher's path | released (vote) | baseline | 35B writes and drives |
|---|---|---|---|---|
| 3 (92) | 4 → vote 71 (refused: 65) → ask 16 → ask 16 → vote | **69, released** | 45 | 83 (merged) |
| 5 (61) | 4 → vote 54 (refused: 50) → ask 16 → vote | **55, released** | 48 | 58 |
| 6 (74) | 4 → vote 49 (refused: 45) → ask 16 → ask 16 → vote | **52, released** | 41 | 46 |

**The loop is closed on small local models.** A 4B writes the questions, a 0.6B chooses the lesson's operations, a
0.6B reader is taught, and each one is gated by the laws. All three chapters were released. The small teacher learned
to ask for more questions when L7 refuses. That decision was absent from its first data, so it is the 35B's rarer
branch, learned. The cost is chapter 3: no merge (its questions apart did not show the pair), 69 against the 35B
loop's 83. With more questions the word search falls (65 → 45 on chapter 3): it is the reader that uses them.

### 7.16 The small loop beyond books (2026-11-28)

`WRITER_MODEL=mlx-community/Qwen3-4B-4bit okay-teach drive <domain> <sealed> small:runs/teacher-c/…` (`runs/t22.zsh`).
These are domains described by a spec or in code, not by a book. They have four languages, and the small teacher
never saw a lesson on them:

| domain | path | released | baseline | before (35B writes) |
|---|---|---|---|---|
| residence documents (56; en/pl/ru/uk) | 4 → one adapter 51 → check → vote 51 → release | **51 (91%)** | 16 | 52 (the 35B driving) |
| tax rules (192; en/pl/ru/uk) | 4 → one adapter 94 → check → vote **125** → release | **125 (65%)** | 60 | 141 (T10; baseline 115) |

The 4B writes Polish, Russian and Ukrainian questions well enough for both: residence pl 14/14, uk 12/14; tax rules
each language 29–34 of 48. On tax rules the 35B-written lesson is still better (141), with 768 questions against 4 a
language here. The small teacher released at the first vote that passed. That is right by the laws, but it leaves
questions on the table.

### 7.17 Labels cleaned by a vote (2026-11-29, SPRINT T24)

The page can carry one adapter, not three. On okay-tax's 192 the vote of three adapter-387 reads 151, one 145; adapters
taught on all 1187 of the teacher's questions read only 124–132. `okay-teach clean` lets the three adapters read the
teacher's own questions and keeps a question when the vote's first reading is its label: 1031 of 1187 kept. The most
dropped: "half of the income excluded" read as "joint filing" 21, "children" read as "the children's relief paid back"
9 — neighbours, where a slip of the writer and a hard question look alike.

One adapter on the 1031, 2 epochs: **144** of 192, in two 160, and a bar at 0.697 answers 25 with none wrong. The
cleaning wins back what the extra questions lost (124–132 → 144), but it does not beat 387 questions alone (145), and
does not reach the vote; 3 epochs read fewer (139, no bar holds). The vote's gain is in its diversity, not in cleaner
labels.

A trap found on the way: training's `adapter.safetensors` (mlx-scala's names) loads without an error and changes
nothing; the reader then reads untaught (13 of 192). `OnGpu.readerFile` now always loads the page's
`reader.adapter.safetensors`, given a directory or either file.

### 7.18 The vote distilled by drawn targets (2026-11-30, negative)

`okay-teach distil`: each of the 1187 teacher's questions gets a target half its label, half the three adapter-387's
votes (2 a best reading, 1 a runner-up; `Vote.target`), and each epoch draws one meaning from it (`OnGpu.trainEach`) —
the expected gradient of the weighted loss with the loss the trainer has. The label's mean share came to 0.78. One
adapter, 2 epochs: **92** of 192 (in two 120), against 145 for adapter-387 alone and 151 for the vote.

A drawn target is a wrong answer taught as right about one time in five: the reader learns the runner-ups as answers
and its first reading falls apart (neighbours swap: lump.health ↔ scale.health, family4 ↔ children). Soft knowledge
needs a loss over the options' probabilities (a listwise loss toward the vote's distribution), not hard draws; with
mlx-scala's loss as it is, the page keeps adapter-387.

### 7.19 A small writer taught on the 35B's questions (2026-12-01, SPRINT T26)

`okay-teach writer-train`: Qwen3-4B-4bit + LoRA (rank 16, 2 epochs) on 228 tasks of the teacher (`Teacher.task`
rebuilt) with the 35B's replies — tax rules asked 4 and 8 a language, residence; served by okay-mlx as
`mlx-community/Qwen3-4B-4bit+tax-writer`. One recipe for all writers: 8 a language a rule, a reader 2 epochs, the 192:

| writer | questions kept | reader right of 192 | in two |
|---|---|---|---|
| the 35B (p1-tax cases.2-n8) | 800 | 144 | 163 |
| 4B taught on the 35B's | 670 | 119 | 137 |
| 4B untaught | 793 | 115 | 138 |

The taught writer copies little (40 of its 665 questions are the 35B's word for word) but writes fewer — Polish 140
of 200: taught on replies of 4 and of 8 lines, it often stops short of 8. Its questions teach a little better than
the untaught 4B's (+4, one seed: within noise) and far below the 35B's (−25). The loss was still 0.90 after two epochs;
228 tasks are few. Next for a writer: every reply of the 35B there is (books, residence, valid sets: ~30 thousand
lines), more epochs, n as the task asks it (a reply cut or padded to n lines) — measured the same way.

### 7.20 The taught reader carried to okay-migrant (2026-12-02, SPRINT T27)

okay-migrant's six areas (CUKR, arrival, PESEL, the single permit, permanent residence, the EU resident) as a domain
(`examples/migrant.json`), 48 sealed questions written by hand before any lesson. The 35B drove the lesson: 93
questions → 44 of 48, 285 → 48 (the vote), 470 → 47, the questions apart 46 of 48, released (words 33, untaught 12).
The page takes the released competence's first adapter (the rule, not the best on the sealed set — choosing by it
would tune on it): alone 47 of 48. In okay-migrant's page, in Chromium on WebGPU, it reads 47 of 48 — the same miss
("I'm Ukrainian with UKR status, can I now get the new three year card…" read as the single permit), the first
reading 12 s with the model's load, then 0.3 s. A small domain with distinct areas is learned in one lesson; the
tax rules' 24 neighbours are where a reader stays short.

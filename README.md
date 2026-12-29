# okay-teach

Teach a small model a domain, and make a big model write formal rules by choosing.

Three doors to one tool: the command `okay-teach` (`bin/okay-teach`), MCP tools for a model (`okay-teach mcp`),
and the skill `skills/teach-a-model` for an agent — `scripts/install.zsh` sets up the first and the third and
prints how to add the second.

- `Domain` — a space of meanings ([okay-frames](https://github.com/okay-effects/okay-frames)) and how a reader is
  asked about it.
- `Reader` — a text read by a language model in the space, optionally calibrated (content-free).
- `Teacher` — questions written by a teacher model, kept only when the space reaches their meaning.
- `Bar` — the margin under which a reading asks instead of answering, so wrong answers stay rare.
- `Choose`, `RuleSpace`, `RuleTeacher` — a model that cannot write Datalog whole builds it choice by choice, judged
  by a book's exercises.
- `OnGpu` — the reader and the LoRA training on Apple's GPU (MLX); `Teach` — the command.

The aim — models teaching models, recursively — and its formal model: `specs/theory.md`. How to use it: `GUIDE.md`.
The tools: `specs/teach.md`. The work: `SPRINT.md`. Built on [okay-effects](https://github.com/okay-effects).

## A page from links to literature

A person gives links; the laws in the texts are found, judged by code and put into a page that reads questions in one's
own words with a small model, in the browser: <https://okay-effects.github.io/okay-teach/> (`specs/links.md`). A source
whose terms forbid language models is not read. The first domain is read from `examples/formulas.links`, Wikibooks and
Wikipedia (CC BY-SA 4.0), each formula shown with its words and its link.

## A book read into solvers

The same page reads a book or an article: a link of Wikipedia, a file or a pasted text, on the device, with no model.
Its formulas become solvers with plain names and units, proved by the text's own numbers where it has them. A solver is
an effect of whoever writes a program, a person or a language model: `work <- work(force = 50 N, distance = 12 m)` is
performed, and the program goes on from the value. Its text is indexed beside them by
counting, as a matrix: a question finds its passages and its solvers at once, and a value that is missing is looked for
in the text, tables too. The language, its limits and what was measured: `specs/solvers.md`.

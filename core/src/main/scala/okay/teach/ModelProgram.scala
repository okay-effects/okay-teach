package okay.teach

import okay.calc.Quantity
import okay.effects.json.Json
import okay.llm.{Ask, Llm, Sampling}
import okay.scala3.*
import okay.teach.equations.Said

/**
 * A LANGUAGE MODEL AS THE PROGRAM (specs/solvers.md §1): it writes lines, each solver it names is performed, the
 * value is put after the line, and it goes on from there. A line refused is given back with the reason: the model mends
 * it. It is shown the signatures alone, never how a solver answers, and it computes nothing.
 */
object ModelProgram:
  /** the book as a model is told it: the language and every signature; the same text serves any model, pasted */
  def card(book: Solvers, contents: Vector[String] = Vector.empty): String =
    val find = if contents.isEmpty then "" else "\nfind \"words\"                                 " +
      "searches the text of the book, by words of its own language:\n" + " " * 46 +
      "its sentences and more solvers come back.\n" +
      "An amount stands in the question or in what was found: one of your memory is refused.\n" +
      s"The text speaks of: ${contents.mkString("; ")}"
    val shown = example(book).fold("")((of, lines) => s"\n\nFor example, to find $of:\n$lines")
    s"""You answer questions by a program over solvers. You compute nothing yourself: a solver is performed and its
       |value comes back to you. A line is one of:
       |name <- solver(value = 5 kg, other = name)   performs a solver
       |name = a - 2 * b                             computes from names and numbers with units
       |give name                                    ends the program with the answer$find
       |A solver relates its values: give it all of them but one, and the one you leave out is what comes back. Leave
       |out what you want to know, whichever it is. A value with "=" after its unit is usual and need not be given. A
       |number is written with its unit as the question says it. `value = ask` asks the person for a value that the
       |question does not say.
       |
       |The solvers:
       |${book.all.map(_.signature).mkString("\n")}$shown""".stripMargin

  /** a question with what the book has for it, to be given to a model whole: its solvers and passages */
  def card(shelf: Shelf, question: String, solvers: Int, passages: Int): String =
    val near = shelf.near(question, solvers)
    val says = shelf.find(question, passages).map(f => s"[${f.heading}]\n${f.passage}")
    (if near.isEmpty then "Answer by the text alone. If it does not say, reply: the text does not say."
     else card(Solvers(near))) +
      (if says.isEmpty then "" else s"\n\nThe text says:\n${says.mkString("\n\n")}") + s"\n\nThe question: $question"

  /** a program of one line over the book's first solver of some values: what it finds, and its text */
  def example(book: Solvers): Option[(String, String)] =
    book.all.find(s => s.way.kind == "formula" && s.values.size > 2).map { s =>
      val given_ = s.values.tail.filter(_.usual.isEmpty).zipWithIndex.map((v, i) =>
        s"${v.name} = ${i + 2}${if v.unit == "1" then "" else s" ${v.unit}"}")
      (s.values.head.name, s"x <- ${s.name}(${given_.mkString(", ")})\ngive x") }

  private def message(role: String, text: String) = Json.obj("role" -> Json.Str(role), "content" -> Json.Str(text))

  private val withUnit = """(?:^|[^\w.])(\d+(?:[.,]\d+)?)\s*[A-Za-zµΩ]""".r
  private def number(s: String) = BigDecimal(s.replace(',', '.')).bigDecimal.stripTrailingZeros
  /** every number of a text; one written in groups (13 600) is one, and its groups too */
  private def numbers(text: String): Vector[java.math.BigDecimal] =
    val one = """\d+(?:[.,]\d+)?""".r
    val grouped = """\d{1,3}(?:[ \u00a0\u202f]\d{3})+(?!\d)""".r
    (one.findAllIn(text) ++ grouped.findAllIn(text).map(_.filter(_.isDigit))).map(number).toVector

  /** what came of it: the answer, the lines with their values, and how many times the model was asked */
  final case class Performed(answer: Either[String, Quantity], lines: Vector[String], asked: Int)

  /** `contents`: what the book's text speaks of, if it can be searched; `shown`: the solvers put on
   * the card, those of a large book that the question is about (`Shelf.near`); every solver of `book` can be
   * performed */
  def solve[R[_]](book: Solvers, question: String, rounds: Int = 4,
      contents: Vector[String] = Vector.empty, shown: Option[Solvers] = None)(
      using In[Llm, R], In[Solve, R]): Performed ! R =
    val system = card(shown.getOrElse(book), contents) + "\n\nReply with the program's lines alone. " +
      "If no solver here can answer, reply: none"
    def go(known: Map[String, Quantity], done: Vector[String], why: String, n: Int): Performed ! R =
      if n >= rounds then pure(Performed(Left(why), done, n))
      else
        val soFar = if done.isEmpty && why.isEmpty then Vector.empty
          else Vector(message("assistant", if done.isEmpty then "# nothing yet" else done.mkString("\n")),
            message("user", (if why.isEmpty then "" else s"This line was refused, $why\n") +
              "Write the lines that follow."))
        Llm.complete[R](Ask(Vector(message("system", system), message("user", question)) ++ soFar, maxTokens = 400,
          sampling = Sampling(temperature = Some(0.0)))).flatMap { d =>
          val text = d.reply.content.trim
          if text.takeWhile(_.isLetter).equalsIgnoreCase("none") then
            pure(Performed(Left("no solver here answers this"), done, n + 1))
          else lines(Program.bare(text), known, done).flatMap {
            case (_, all, Some(Right(q))) => pure(Performed(Right(q), all, n + 1))
            case (now, all, Some(Left(w))) => go(now, all, w, n + 1)
            case (now, all, None) => go(now, all, "", n + 1) } }

    /** with a text to search, an amount of the model's own memory is refused: it stands in the question, in what was
     * found or in what was computed; small whole numbers may have been said in words */
    def remembered(l: Line, done: Vector[String]): Option[String] =
      val said = (question +: done).flatMap(numbers).toSet
      // the same amount in other units is the same: 0,15 г/см³ is 150 kg/m^3
      def amounts(t: String) = Said.in(t).map(_.quantity).filterNot(_.dim.isNone)
      lazy val worth = (question +: done).flatMap(amounts).toSet
      val written = l match
        case Line.Perform(_, _, as) => as.collect { case (_, Arg.Of(_, w)) => w }
        case Line.Let(_, _, w) => Vector(w)
        case Line.Give(_, w) => Vector(w)
        case Line.Find(_) => Vector.empty
      Option.when(contents.nonEmpty)(written).toVector.flatten
        .filterNot(w => amounts(w).nonEmpty && amounts(w).forall(worth))
        .flatMap(withUnit.findAllMatchIn(_).map(_.group(1)))
        .find(n => { val x = number(n); !said(x) && !(BigDecimal(x).isWhole && BigDecimal(x) <= 12) })
        .map(n => s"`$l`: neither the question nor the text found says $n: " +
          "search the text for it")

    /** line by line, each performed before the next is looked at, until one gives or is refused */
    def lines(ls: Vector[String], known: Map[String, Quantity], done: Vector[String])
        : (Map[String, Quantity], Vector[String], Option[Either[String, Quantity]]) ! R = ls.headOption match
      case None => pure((known, done, None))
      case Some(text) =>
        val dims = known.view.mapValues(_.dim).toMap
        Program.line(text).flatMap(l => Program(Vector(l)).check(book, dims).map(_ => l))
          .flatMap(l => remembered(l, done).toLeft(l)) match
          case Left(why) => pure((known, done, Some(Left(why))))
          // what is found is read before the next line is written
          case Right(l: Line.Find) if done.contains(l.toString) =>
            pure((known, done, Some(Left(s"`$l` was searched already: what it found stands under it; " +
              "use it, or other words"))))
          case Right(l @ Line.Find(t)) => Solve.find[R](t).map(fs =>
            (known, (done :+ l.toString) ++ Program.found(fs), None))
          case Right(l: (Line.Give | Line.Let | Line.Perform)) => Program.step[R](known, l).flatMap {
            case Left(why) => pure((known, done, Some(Left(s"`$l`: $why"))))
            case Right((q, _)) =>
              val said = done :+ s"$l   # ${Amount.show(q)}"
              l match
                case Line.Give(_, _) => pure((known, said, Some(Right(q))))
                case Line.Let(n, _, _) => lines(ls.tail, known + (n -> q), said)
                case Line.Perform(n, _, _) => lines(ls.tail, known + (n -> q), said) }
    go(Map.empty, Vector.empty, "", 0)

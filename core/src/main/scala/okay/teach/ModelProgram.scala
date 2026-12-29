package okay.teach

import okay.calc.Quantity
import okay.effects.json.Json
import okay.llm.{Ask, Llm, Sampling}
import okay.scala3.*

/**
 * A LANGUAGE MODEL AS THE PROGRAM (specs/solvers.md §1): it writes lines, each solver it names is performed, the
 * value is put after the line, and it goes on from there. A line refused is given back with the reason: the model mends
 * it. It is shown the signatures alone, never how a solver answers, and it computes nothing.
 */
object ModelProgram:
  /** the book as a model is told it: the language and every signature; the same text serves any model, pasted */
  def card(book: Solvers): String =
    val ops = book.all.map(s => s"${s.name}(${s.values.map(v => s"${v.name}: ${v.unit}" +
      v.usual.fold("")(u => s" = $u")).mkString(", ")})" + (s.way match
        case ByPlan(_) => s" gives ${s.values.head.name}"
        case _ => "") + (if s.about.isEmpty then "" else s"   # ${s.about}"))
    val shown = example(book).fold("")((of, lines) => s"\n\nFor example, to find $of:\n$lines")
    s"""You answer questions by a program over solvers. You compute nothing yourself: a solver is performed and its
       |value comes back to you. A line is one of:
       |name <- solver(value = 5 kg, other = name)   performs a solver
       |name = a - 2 * b                             computes from names and numbers with units
       |give name                                    ends the program with the answer
       |A solver relates its values: give it all of them but one, and the one you leave out is what comes back. Leave
       |out what you want to know, whichever it is. A value with "=" after its unit is usual and need not be given. A
       |number is written with its unit as the question says it. `value = ask` asks the person for a value that the
       |question does not say.
       |
       |The solvers:
       |${ops.mkString("\n")}$shown""".stripMargin

  /** a program of one line over the book's first solver of some values: what it finds, and its text */
  def example(book: Solvers): Option[(String, String)] =
    book.all.find(s => s.way.kind == "formula" && s.values.size > 2).map { s =>
      val given_ = s.values.tail.filter(_.usual.isEmpty).zipWithIndex.map((v, i) =>
        s"${v.name} = ${i + 2}${if v.unit == "1" then "" else s" ${v.unit}"}")
      (s.values.head.name, s"x <- ${s.name}(${given_.mkString(", ")})\ngive x") }

  private def message(role: String, text: String) = Json.obj("role" -> Json.Str(role), "content" -> Json.Str(text))

  /** what came of it: the answer, the lines with their values, and how many times the model was asked */
  final case class Performed(answer: Either[String, Quantity], lines: Vector[String], asked: Int)

  def solve[R[_]](book: Solvers, question: String, rounds: Int = 4)(using In[Llm, R], In[Solve, R]): Performed ! R =
    val system = card(book) + "\n\nReply with the program's lines alone. If no solver here can answer, reply: none"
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

    /** line by line, each performed before the next is looked at, until one gives or is refused */
    def lines(ls: Vector[String], known: Map[String, Quantity], done: Vector[String])
        : (Map[String, Quantity], Vector[String], Option[Either[String, Quantity]]) ! R = ls.headOption match
      case None => pure((known, done, None))
      case Some(text) =>
        val dims = known.view.mapValues(_.dim).toMap
        Program.line(text).flatMap(l => Program(Vector(l)).check(book, dims).map(_ => l)) match
          case Left(why) => pure((known, done, Some(Left(why))))
          case Right(l) => Program.step[R](known, l).flatMap {
            case Left(why) => pure((known, done, Some(Left(s"`$l`: $why"))))
            case Right((q, _)) =>
              val said = done :+ s"$l   # ${Amount.show(q)}"
              l match
                case Line.Give(_, _) => pure((known, said, Some(Right(q))))
                case Line.Let(n, _, _) => lines(ls.tail, known + (n -> q), said)
                case Line.Perform(n, _, _) => lines(ls.tail, known + (n -> q), said) }
    go(Map.empty, Vector.empty, "", 0)

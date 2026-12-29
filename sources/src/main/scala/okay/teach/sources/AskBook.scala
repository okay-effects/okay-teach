package okay.teach.sources

import java.nio.file.{Files, Path}

import okay.calc.Quantity
import okay.llm.{HttpBackend, Llm}
import okay.scala3.*
import okay.teach.{Amount, ModelProgram, Shelf, Solve, SolverText}

/** `AskBook <book.solvers> <questions> [<text>]`: a language model answers questions by programs over a book's solvers
 * (`ModelProgram`, specs/solvers.md §1). A question a line, `question => 20 N`, or `=> none` where no solver of the
 * book answers it; the program it wrote is shown, and whether the answer is the one expected.
 * With the book's text beside it the model may search it (`find`, specs/solvers.md §6) */
object AskBook:
  def main(args: Array[String]): Unit =
    def env(n: String, or: String) = sys.env.getOrElse(n, or)
    val book = SolverText.parse(Files.readString(Path.of(args(0)))).fold(sys.error, identity)
    val shelf = Shelf(book, args.lift(2).fold(Vector.empty)(f => Passages.of(Files.readString(Path.of(f)))))
    val model = HttpBackend(env("TEACHER_URL", "http://127.0.0.1:8090/v1"),
      env("TEACHER_MODEL", "plain/mlx-community/Qwen4-35B-A3B-oQ4e-mtp"))
    val asked = Files.readString(Path.of(args(1))).linesIterator.filter(_.contains("=>")).toVector.map { l =>
      val (question, expected) = (l.take(l.indexOf("=>")).trim, l.drop(l.indexOf("=>") + 2).trim)
      val t = System.nanoTime
      val got = run(Llm.on(model)(Solve.by[Llm + Solve, Llm, ModelProgram.Performed](book, _ => pure(None),
        shelf.find(_, 3))(
        ModelProgram.solve[Llm + Solve](book, question, contents = shelf.contents))))
      val right = (Quantity.parse(expected), got.answer) match
        case (Some(q), Right(a)) => a.dim == q.dim && (a.value.toBigDecimal - q.value.toBigDecimal).abs <=
          q.value.toBigDecimal.abs * BigDecimal("0.005")
        case (None, Left(_)) => true
        case _ => false
      println(s"${if right then "right" else "WRONG"}  $question => $expected  " +
        s"(${(System.nanoTime - t) / 1000000} ms, asked ${got.asked})")
      got.lines.foreach(x => println(s"    $x"))
      println(s"    = ${got.answer.fold(identity, Amount.show)}")
      (right, got) }
    val wrong = asked.count((r, g) => !r && g.answer.isRight)
    println(s"${asked.count(_._1)} right of ${asked.size}, $wrong wrong answers, the rest without one")

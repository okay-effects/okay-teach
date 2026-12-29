package okay.teach.sources

import java.nio.file.{Files, Path}

import okay.calc.Expr
import okay.effects.json.Json
import okay.teach.{ByFormula, Formulas, Shelf, Solver, Solvers}

import scala.jdk.CollectionConverters.*

/** `Shortlist <laws.json> <questions.tsv> <texts dir>`: does the matrix find the solver a question is about
 * (`Shelf.near`, specs/solvers.md §6)? By the solvers' own words alone, and with the passages they were read in */
object Shortlist:
  def main(args: Array[String]): Unit =
    val laws = Formulas.fromJson(Json.fromText(Files.readString(Path.of(args(0)))))
    val book = Solvers(laws.map(f => Solver(f.name, f.about, f.vars,
      ByFormula(f.vars.head.name, Expr.parse(f.right).fold(sys.error, identity)), f.from)))
    val texts = Files.list(Path.of(args(2))).iterator.asScala.toVector.filter(_.toString.endsWith(".txt")).sorted
    val shelf = Shelf(book, texts.flatMap(f => Passages.of(Files.readString(f))))
    val says = laws.flatMap(f => f.vars.map(v => s"find: ${Formulas.say(f, v)}" -> f.name)).toMap
    val asked = Files.readString(Path.of(args(1))).linesIterator.filterNot(_.startsWith("#")).map(_.split("\t"))
      .flatMap(r => says.get(r(0).takeWhile(_ != ';')).map((_, r(1), r(2)))).toVector
    println(s"${book.all.size} solvers, ${texts.size} texts, ${asked.size} questions of a law here")
    for units <- Vector(0.0, 1.0); share <- Vector(0.0, 0.5, 1.0) do
      val at = asked.map((law, lang, q) => lang -> shelf.near(q, book.all.size, share, units).indexWhere(_.name == law))
      def within(n: Int, xs: Vector[(String, Int)]) = xs.count((_, i) => i >= 0 && i < n)
      println(s"units $units, the text's share $share: first ${within(1, at)}, in three ${within(3, at)}, " +
        s"in five ${within(5, at)}   " +
        at.groupBy(_._1).toVector.sortBy(_._1).map((l, xs) => s"$l ${within(3, xs)}/${xs.size}").mkString(" "))

package okay.teach

import okay.calc.Units
import okay.teach.equations.Said

/** a passage of the text beside the solvers it helps to use: its heading, the sentence nearest to what was asked, the
 * whole of it */
final case class Found(heading: String, sentence: String, passage: String, solvers: Vector[Solver])

/** an amount the text itself says for a value: a proposal, with its sentence */
final case class Told(amount: Said, sentence: String)

/**
 * A BOOK FROM BOTH SIDES (specs/solvers.md §6): what it computes, its solvers, and what it says, its text as a matrix.
 * The matrix finds: the passages of a question, the solvers it is about, the amounts said for a value that is missing.
 * The solvers compute. Neither does the work of the other, and no model is needed for either.
 */
final class Shelf(val solvers: Solvers, text: Vector[(String, String)]):
  import Shelf.*
  private val index = Index(Index.cut(text))
  def isEmpty: Boolean = index.passages.isEmpty
  /** its headings: whoever searches knows by them what is there, and in which language */
  def contents: Vector[String] = text.map(_._1.trim).filter(_.nonEmpty).distinct.take(30) match
    case Vector() if !isEmpty => Vector(Index.sentences(text.map(_._2).mkString("\n")).head.take(200))
    case hs => hs
  private lazy val tables: Vector[String] = text.flatMap((_, t) => rows(t)).distinct

  /** the solvers' own words, a passage a solver */
  private val own = Index(solvers.all.map(s => s.name.replace('_', ' ') ->
    (s.about +: s.values.flatMap(v => Vector(v.name.replace('_', ' '), v.means) ++ v.in.values)).mkString("\n")))
  /** the passages a solver was read in: those with the very words */
  private val homes: Vector[Vector[Int]] =
    val said = index.passages.map((h, t) => flat(s"$h $t"))
    solvers.all.map(_.read.map(p => flat(p.words)).filter(_.length > 2).flatMap(w =>
      said.indices.filter(said(_).contains(w))).distinct)

  /** THE SOLVERS A QUESTION IS ABOUT, the nearest first: by their own words, by the passages they were read in, and by
   * the amounts said: how many of them have a place among the solver's values */
  def near(question: String, n: Int, byText: Double = 0.5, byUnits: Double = 1): Vector[Solver] =
    val said = Said.in(question).map(_.quantity.dim).filterNot(_.isNone)
    def fit(s: Solver): Double = if said.isEmpty then 0 else
      1 - said.diff(s.values.flatMap(v => Units.parse(v.unit)).map(_.dim)).size.toDouble / said.size
    val (a, b) = (scaled(own.scores(question)), scaled(index.scores(question)))
    solvers.all.indices.toVector.map(i => i -> (a(i) + byText * homes(i).map(b).maxOption.getOrElse(0.0) +
      byUnits * fit(solvers.all(i))))
      .filter(_._2 > 0).sortBy((i, x) => (-x, i)).take(n).map((i, _) => solvers.all(i))

  /** THE PASSAGES OF A QUESTION, each with the solvers read in it */
  def find(question: String, n: Int): Vector[Found] = index.find(question, n).map { x =>
    val (heading, passage) = index.passages(x.passage)
    // a row of a table says nothing without its caption
    val q = Index.words(question).toSet.filter(index.telling)
    val row = Option.when(x.sentence.contains(" | "))(tables.filter(r => index.told(r, q) > 0 &&
      passage.contains(r.drop(r.lastIndexOf(": ") + 2).takeWhile(_ != ','))).maxByOption(index.told(_, q))).flatten
    Found(heading, row.getOrElse(x.sentence), passage, solvers.all.indices.toVector.filter(homes(_).contains(x.passage))
      .map(solvers.all)) }

  /** WHAT THE TEXT SAYS A VALUE IS: its sentences with an amount of that unit and a word of the value's own; those that
   * share more with `question` first. A bare number says nothing */
  def told(v: Named, question: String, n: Int): Vector[Told] =
    Units.parse(v.unit).map(_.dim).filter(_ => v.unit != "1").fold(Vector.empty) { dim =>
      val mine = Index.words((v.name.replace('_', ' ') +: v.means +: v.in.values.toVector).mkString(" ")).toSet
        .filter(_.length > 3)
      val asked = Index.words(question).toSet.filter(index.telling)
      def amounts(s: String) = Said.in(s).filter(_.quantity.dim == dim)
      // a row of a table only where the question names it
      val rows = tables.filter(index.told(_, mine) > 0).flatMap(r => Option(index.told(r, asked -- mine))
        .filter(_ > 0).toVector.flatMap(by => amounts(r).map(a => (Told(a, r), 2 * by))))
      // every such amount of a sentence, as code does not know which of them is meant
      val all = (rows ++ index.passages.flatMap((_, t) => Index.sentences(t)).distinct.flatMap { s =>
        val by = index.told(s, mine)
        if by == 0 then Vector.empty
        else amounts(s).map(a => (Told(a, s), by + index.told(s, asked))) })
      // where the text speaks of the very thing asked about, others of the kind only distract
      val very = all.filter(x => index.told(x._1.sentence, asked -- mine) > 0)
      (if very.isEmpty then all else very).sortBy(-_._2).distinctBy(_._1.amount.words).take(n).map(_._1) }

  /** the words that keep company here with the telling ones of a question */
  def around(question: String, n: Int): Vector[String] =
    val q = Index.words(question).distinct.filter(w => w.length > 3 && index.telling(w))
      .sortBy(-index.weight(_)).take(3)
    q.toVector.flatMap(index.around(_, n)).distinct.filterNot(w => q.contains(Index.stem(w))).take(n)

object Shelf:
  /** THE ROWS OF A TABLE SAID WHOLE: its caption ends in a unit ("Density of liquids, kg/m³"), a cell that is a number
   * follows the one that names it ("Petrol | 710") */
  def rows(text: String): Vector[String] =
    val none = (Option.empty[(String, String)], Vector.empty[String])
    text.linesIterator.foldLeft(none) { case ((caption, done), l) =>
      if l.contains(" | ") then
        val cells = l.split("\\|").toVector.map(_.trim)
        def number(c: String) = c.matches("\\d[\\d \\u00a0]*([.,]\\d+)?")
        (caption, done ++ caption.toVector.flatMap((of, unit) => cells.zip(cells.drop(1)).collect {
          case (name, n) if name.exists(_.isLetter) && number(n) => s"$of: $name, $n $unit" }))
      else
        val unit = l.drop(l.lastIndexOf(",") + 1).trim.takeWhile(!_.isWhitespace).stripSuffix(".").stripSuffix(":")
        val is = l.contains(",") && l.length < 120 && (Said.in(s"1 $unit") match
          case Vector(one) => !one.quantity.dim.isNone && one.words == s"1 $unit"
          case _ => false)
        (Option.when(is)(l.take(l.lastIndexOf(",")).trim -> unit), done) }._2
  private def flat(s: String): String = Index.plain(s).mkString(" ", " ", " ")
  private def scaled(x: Vector[Double]): Vector[Double] =
    val m = x.maxOption.getOrElse(0.0)
    if m <= 0 then x else x.map(_ / m)

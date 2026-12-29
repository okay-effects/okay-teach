package okay.teach

/**
 * THE LANGUAGE OF SOLVERS AS TEXT (specs/solvers.md §2): how a book read is written, kept and sent. A kind of handler
 * is a word after `by`; `kinds` is where another is added.
 */
final class SolverText(kinds: Vector[Kind] = SolverText.kinds):
  import SolverText.*

  def parse(text: String): Either[String, Solvers] =
    val lines = text.linesIterator.map(_.stripTrailing).filter(l => l.trim.nonEmpty && !l.trim.startsWith("#")).toVector
    val heads = lines.indices.filter(i => lines(i).startsWith("solver "))
    if lines.nonEmpty && !heads.headOption.contains(0) then
      Left(s"`solver name: what it is for` was expected, found `${lines.head.trim}`")
    else
      heads.zip(heads.drop(1) :+ lines.size).foldLeft[Either[String, Vector[Solver]]](Right(Vector.empty)) {
        case (acc, (from, to)) => acc.flatMap(done => one(lines.slice(from, to)).map(done :+ _)) }
        .map(Solvers(_)).flatMap(s => s.check.map(_ => s))

  private def one(lines: Vector[String]): Either[String, Solver] = lines.head match
    case head(name, about) =>
      val body = lines.tail.map(_.trim)
      val (own, rest) = body.span(!_.startsWith("by "))
      val (way, notes) = rest.span(l => !l.startsWith("read \"") && !l.startsWith("proved \""))
      for
        values <- each(own)(value)
        by <- way.headOption.toRight("it does not say how it answers (`by formula ...`)")
        (word, first) = by.drop(3).trim.span(_ != ' ')
        kind <- kinds.find(_.word == word)
          .toRight(s"no kind '$word' of solver; there are: ${kinds.map(_.word).mkString(", ")}")
        read <- kind.read(values, (first.trim +: way.tail).filter(_.nonEmpty))
        said <- each(notes) {
          case readAt(w, from) => Right(Left(Place(from, w)))
          case proved(w) => Right(Right(w))
          case other => Left(s"`read \"words\" from place` or `proved \"words\"` was expected, found `$other`") }
      yield Solver(name, Option(about).fold("")(_.trim), values, read, said.collect { case Left(p) => p },
        said.collect { case Right(w) => w })
    case other => Left(s"`solver name: what it is for` was expected, found `$other`")

  private def value(line: String): Either[String, Named] =
    val parts = line.split(" \\| ").toVector.map(_.trim)
    val in = parts.tail.collect { case named(lang, word) => lang -> word }.toMap
    parts.head match
      case slot(name, unit, usual, means) => Right(Named(name, Option(means).fold("")(_.trim), unit.trim, in,
        Option(usual).map(_.trim)))
      case other => Left(s"`value: unit, what it is` was expected, found `$other`")

object SolverText:
  val kinds: Vector[Kind] = Vector(ByFormula.kind, ByPlan.kind)
  private val head = """solver ([A-Za-z_][A-Za-z0-9_]*)(?::\s*(.*))?""".r
  private val slot = """([A-Za-z_][A-Za-z0-9_]*):\s*([^,=]+?)\s*(?:=\s*([^,]+?)\s*)?(?:,\s*(.*))?""".r
  private val named = """([a-z]{2}) (.+)""".r
  private val readAt = "read \"([^\"]*)\"(?: from (.*))?".r
  private val proved = "proved \"([^\"]*)\"".r
  private def each[A, B](xs: Vector[A])(f: A => Either[String, B]): Either[String, Vector[B]] =
    xs.foldLeft[Either[String, Vector[B]]](Right(Vector.empty))((acc, x) => acc.flatMap(done => f(x).map(done :+ _)))

  def parse(text: String): Either[String, Solvers] = SolverText().parse(text)

  /** one line, with no sign of the language's own in it */
  private def plain(s: String) = s.replace('"', '\u201d').replaceAll("\\s+", " ").replace(" | ", " ").trim
  def value(v: Named): String = s"${v.name}: ${v.unit}${v.usual.fold("")(u => s" = $u")}" +
    (if v.means.isEmpty then "" else s", ${plain(v.means)}")
  def write(s: Solver): String =
    val by = s.way.lines match
      case Vector(one) => Vector(s"  by ${s.way.kind} $one")
      case more => s"  by ${s.way.kind}" +: more.map("    " + _)
    ((s"solver ${s.name}${if s.about.isEmpty then "" else s": ${plain(s.about)}"}" +:
      s.values.map(v => "  " + value(v) + v.in.toVector.sorted.map((l, w) => s" | $l ${plain(w)}").mkString)) ++ by ++
      s.read.map(p => s"  read \"${plain(p.words)}\"${if p.url.isEmpty then "" else s" from ${plain(p.url)}"}") ++
      s.proved.map(w => s"  proved \"${plain(w)}\"")).mkString("\n")
  def write(book: Solvers): String = book.all.map(write).mkString("", "\n\n", "\n")

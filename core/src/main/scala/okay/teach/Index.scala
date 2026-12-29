package okay.teach

import scala.collection.mutable

/** a passage found: its place among the others, how near, and its sentence nearest to what was asked */
final case class Near(passage: Int, score: Double, sentence: String)

/**
 * A TEXT AS MATRICES, made by counting alone (specs/solvers.md §6; tried in book-matrix): no model reads it.
 *  - passages by words: how often each word stands in each passage, a rare word weighing more (BM25); it finds;
 *  - words by words: which stand near each other (PPMI), pressed to `k` numbers a word (SVD); it tells related words.
 * They propose: what is found is the text's own passage, and nothing is concluded from it.
 */
final class Index(val passages: Vector[(String, String)], k: Int = 50):
  import Index.*

  private val docs = passages.map((h, t) => words(s"$h\n$t"))
  private val frequent = docs.map(_.groupMapReduce(identity)(_ => 1)(_ + _))
  private val holding = frequent.flatMap(_.keys).groupMapReduce(identity)(_ => 1)(_ + _)
  private val mean = docs.map(_.length).sum.toDouble / math.max(1, docs.size)
  def weight(w: String): Double =
    val d = holding.getOrElse(w, 0)
    math.log(1 + (docs.size - d + 0.5) / (d + 0.5))
  /** a word of more than two passages in three says nothing; in a text of a few passages none is judged so */
  def telling(w: String): Boolean = w.length > 1 && holding.contains(w) && (docs.size < 5 || weight(w) > math.log(1.5))

  /** how near each passage is to the words of a question */
  def scores(question: String): Vector[Double] =
    val q = words(question).distinct
    docs.indices.toVector.map(i => q.map { w =>
      val f = frequent(i).getOrElse(w, 0).toDouble
      weight(w) * f * 2.2 / (f + 1.2 * (0.25 + 0.75 * docs(i).length / mean)) }.sum)

  /** the nearest passages, of those that share a telling word with what is asked */
  def find(question: String, n: Int): Vector[Near] =
    val q = words(question).toSet.filter(telling)
    val s = scores(question)
    docs.indices.toVector.filter(i => q.exists(frequent(i).contains)).sortBy(-s(_)).take(n)
      .map(i => Near(i, s(i), sentences(passages(i)._2).maxByOption(told(_, q)).getOrElse("")))
  /** how much of these words a sentence says */
  def told(sentence: String, q: Set[String]): Double = words(sentence).distinct.filter(q).map(weight).sum

  /** the words seen often enough to have company, the commonest first; the rows of the pressed matrix */
  private lazy val (vocabulary, vectors) =
    val seen = docs.flatten.groupMapReduce(identity)(_ => 1)(_ + _)
    val ws = seen.toVector.filter(_._2 >= 3).sortBy((w, n) => (-n, w)).map(_._1).toArray
    val id = ws.zipWithIndex.toMap
    (id, if ws.length < 4 then ws.map(_ => Array(0f))
      else pressed(together(docs.map(_.map(id.getOrElse(_, -1))), ws.length), math.min(k, ws.length / 2)).map(unit))
  /** the words that keep the same company in this text */
  def around(word: String, n: Int): Vector[String] = words(word).headOption.flatMap(vocabulary.get).fold(Vector.empty)(
    i => vocabulary.toVector.filter((w, j) => j != i && w.length > 3 && telling(w))
      .map((w, j) => w -> dot(vectors(i), vectors(j))).filter(_._2 > 0.3).sortBy((w, x) => (-x, w)).take(n)
      .map((w, _) => shown.getOrElse(w, w)))
  /** a stem as the text writes it most often */
  private lazy val shown: Map[String, String] = passages.flatMap((_, t) => plain(t)).groupBy(stem).map((s, ws) =>
    s -> ws.groupMapReduce(identity)(_ => 1)(_ + _).maxBy((w, c) => (c, w))._1)

object Index:
  /** the words as written, in small letters; ё is written both ways */
  def plain(text: String): Array[String] =
    val out = mutable.ArrayBuffer[String]()
    val now = StringBuilder()
    def close() = if now.nonEmpty then { out += now.toString; now.clear() }
    text.foreach(c => if c.isLetterOrDigit then now += (if c == 'ё' || c == 'Ё' then 'е' else c.toLower) else close())
    close()
    out.toArray
  /** the forms of a word made one by its beginning: `resistance`, `resistor`; `давление`, `давления` */
  def stem(w: String): String = if w.length <= 5 then w else w.take(math.max(5, w.length - 3))
  def words(text: String): Array[String] = plain(text).map(stem)

  def sentences(text: String): Vector[String] =
    val out = mutable.ArrayBuffer(StringBuilder())
    for i <- text.indices do
      val c = text(i)
      val ends = c == '\n' || c.isWhitespace && i > 0 && ".!?…".contains(text(i - 1))
      if ends then out += StringBuilder() else out.last += c
    out.toVector.map(_.toString.trim).filter(_.nonEmpty)

  /** a long passage cut by its paragraphs, short ones joined: what is found is read at a glance */
  def cut(passages: Vector[(String, String)], size: Int = 700): Vector[(String, String)] = passages.flatMap((h, t) =>
    t.linesIterator.map(_.trim).filter(_.nonEmpty).foldLeft(Vector.empty[String])((ps, l) =>
      if ps.nonEmpty && ps.last.length + l.length < size then ps.init :+ s"${ps.last}\n$l" else ps :+ l).map(h -> _))

  private def dot(a: Array[Float], b: Array[Float]): Float =
    var s = 0f; var i = 0
    while i < a.length do { s += a(i) * b(i); i += 1 }
    s
  private def unit(a: Array[Float]): Array[Float] =
    val n = math.sqrt(dot(a, a)).toFloat
    if n == 0 then a else a.map(_ / n)

  /** a sparse symmetric matrix by its rows */
  private final class Sparse(val at: Array[Array[Int]], val value: Array[Array[Float]]):
    def times(m: Array[Array[Float]]): Array[Array[Float]] = Array.tabulate(at.length) { i =>
      val out = new Array[Float](m(0).length)
      var j = 0
      while j < at(i).length do
        val r = m(at(i)(j)); val x = value(i)(j)
        var c = 0
        while c < out.length do { out(c) += x * r(c); c += 1 }
        j += 1
      out }

  /** words within five of each other, the nearer the more; then how much oftener than by chance. Chance is taken of
    * both sides alike, so the matrix is symmetric */
  private def together(docs: Vector[Array[Int]], n: Int): Sparse =
    val m = Array.fill(n)(mutable.HashMap[Int, Double]())
    for t <- docs; i <- t.indices; d <- 1 to 5 if i + d < t.length && t(i) >= 0 && t(i + d) >= 0 do
      m(t(i))(t(i + d)) = m(t(i)).getOrElse(t(i + d), 0.0) + 1.0 / d
      m(t(i + d))(t(i)) = m(t(i + d)).getOrElse(t(i), 0.0) + 1.0 / d
    val sum = m.map(_.values.sum)
    val total = sum.sum
    val rows = m.indices.toArray.map(i => m(i).toArray.sortBy(_._1).flatMap { (j, x) =>
      val v = math.log(x * total / (sum(i) * sum(j)))
      Option.when(v > 0)((j, v.toFloat)) })
    Sparse(rows.map(_.map(_._1)), rows.map(_.map(_._2)))

  /** the strongest `k` directions of a symmetric matrix, a row a word (power iteration on a block) */
  private def pressed(m: Sparse, k: Int): Array[Array[Float]] =
    val random = scala.util.Random(1)
    val wide = math.min(m.at.length, k + 10)
    var q = orthogonal(Array.fill(m.at.length, wide)(random.nextGaussian().toFloat))
    for _ <- 1 to 6 do q = orthogonal(m.times(q))
    val b = m.times(q)
    val size = Array.tabulate(wide)(j => math.sqrt(b.iterator.map(r => r(j).toDouble * r(j)).sum))
    val kept = size.indices.sortBy(-size(_)).take(k).toArray
    q.map(r => kept.map(j => (r(j) * math.sqrt(size(j))).toFloat))

  private def orthogonal(m: Array[Array[Float]]): Array[Array[Float]] =
    val c = m.transpose
    for _ <- 1 to 2; i <- c.indices do
      var j = 0
      while j < i do
        val x = dot(c(i), c(j))
        var r = 0
        while r < c(i).length do { c(i)(r) -= x * c(j)(r); r += 1 }
        j += 1
      c(i) = unit(c(i))
    c.transpose

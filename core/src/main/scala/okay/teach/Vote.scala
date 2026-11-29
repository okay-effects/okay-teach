package okay.teach

/**
 * READERS VOTING (specs/teach.md §7.8): several adapters taught on the same domain with other seeds read the same
 * text; each gives two votes to its best reading and one to its runner-up; the most voted is the answer, the next
 * the second. On the book's 98 questions four adapters voted 79 first and 91 in two — each alone 68 to 74 and 85 to
 * 89. Their AGREEMENT is no guarantee: all four agreed on 53 and 5 of them were wrong (they learn the same mistakes
 * from the same teacher); a bar still needs its calibration.
 */
object Vote:
  /** the vote over readers' (best, runner-up): the first two meanings, and how many votes the first had of all */
  final case class Voted[T](first: Option[T], second: Option[T], votes: Int, of: Int):
    def inTwo(meant: T): Boolean = first.contains(meant) || second.contains(meant)

  def of[T](readings: Vector[(Option[T], Option[T])]): Voted[T] =
    val order = readings.flatMap((a, b) => a.toVector ++ b.toVector).distinct
    val votes = order.map(m => m -> readings.map((a, b) =>
      (if a.contains(m) then 2 else 0) + (if b.contains(m) then 1 else 0)).sum)
    // the most voted first; a tie goes to the meaning read first by the first reader
    val ranked = votes.sortBy(-_._2)
    Voted(ranked.headOption.map(_._1), ranked.lift(1).map(_._1), ranked.headOption.fold(0)(_._2), 3 * readings.size)

  /**
   * A VOTE AS A TARGET (§7.18, distillation): the label's share, the rest the readers' votes in proportion (2 a best
   * reading, 1 a runner-up). One reader is taught on these by drawing a question's target anew each epoch — the
   * expected gradient that of the weighted loss, with the loss the trainer has
   */
  def target[T](label: T, readings: Vector[(Option[T], Option[T])], labelShare: Double = 0.5): Vector[(T, Double)] =
    val votes = readings.flatMap((a, b) => a.map(_ -> 2.0).toVector ++ b.map(_ -> 1.0).toVector)
    val all = votes.map(_._2).sum
    val parts = (label -> (if all == 0 then 1.0 else labelShare)) +:
      (if all == 0 then Vector.empty else votes.map((m, v) => m -> (1 - labelShare) * v / all))
    parts.groupMapReduce(_._1)(_._2)(_ + _).toVector.sortBy(-_._2)

  /** one meaning drawn from a target by `u` in [0, 1) */
  def draw[T](target: Vector[(T, Double)], u: Double): T =
    val cum = target.scanLeft(0.0)(_ + _._2).tail
    target(math.max(0, cum.indexWhere(u < _)) min (target.size - 1))._1

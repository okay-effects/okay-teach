package okay.teach.page

import okay.scala3.*
import okay.teach.{DomainSpec, Formulas}

/** how far the model's loading is: the file, the bytes so far of all, from the device's cache or the network */
final case class Loading(file: String, done: Double, total: Double, fromDevice: Boolean):
  def fraction: Double = if total <= 0 then 0 else math.min(1.0, done / total)
object Loading:
  /** the step after the files: the model placed on the device's GPU */
  val prepare = "prepare"

/** a question read: its meaning, and whether it is sure (read two ways, and they agree) */
final case class Understood(meaning: DomainSpec.Meaning, sure: Boolean)
object Understood:
  /** agreed: that; else the one that names a law, the calibrated first: "none" would hide what the other found, and a
   * person told to check sees at once that it is not what they asked */
  def of(plain: DomainSpec.Meaning, calibrated: DomainSpec.Meaning): Understood =
    def names(m: DomainSpec.Meaning) = !m.contains("find" -> Formulas.none)
    if plain == calibrated then Understood(plain, sure = true)
    else Understood(if names(calibrated) then calibrated else plain, sure = false)

/** THE TAUGHT READER, as the page asks it: a question into its meaning, or why it could not run here; and while it
 * loads, how far it is (`None` once it is ready or has failed) */
enum QuestionReader[X]:
  case Read(question: String) extends QuestionReader[Either[String, Understood]]
  case Progress() extends QuestionReader[Option[Loading]]

object QuestionReader:
  def read[R[_]](question: String)(using In[QuestionReader, R]): Either[String, Understood] ! R =
    perform[QuestionReader](Read(question))
  def progress[R[_]](using In[QuestionReader, R]): Option[Loading] ! R = perform[QuestionReader](Progress())

  /** a reader by a function: tests, a face with no device */
  def by[R[_], Rest[_], A](answer: String => Either[String, Understood])(p: A ! R)(
      using Split[QuestionReader, R, Rest]): A ! Rest =
    handle(p, Handler.tail[QuestionReader, Rest, A, A](pure)([X] => (op: QuestionReader[X]) => op match
      case Read(q) => answer(q)
      case Progress() => None))

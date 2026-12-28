package okay.teach.page

import okay.effects.json.Json
import okay.scala3.*

/** QUESTIONS TO TRY, in the page's language: loaded when they are asked for, or why they could not be */
enum Examples[X]:
  case Load() extends Examples[Either[String, Vector[String]]]

object Examples:
  def load[R[_]](using In[Examples, R]): Either[String, Vector[String]] ! R = perform[Examples](Load())

  /** `examples.json`: a list of questions for each language; one with no list of its own has the English */
  def of(j: Json, lang: String): Vector[String] =
    j.field(lang).orElse(j.field("en")).fold(Vector.empty)(_.list.map(_.string).toVector)

  def by[R[_], Rest[_], A](loaded: => Either[String, Vector[String]])(p: A ! R)(
      using Split[Examples, R, Rest]): A ! Rest =
    handle(p, Handler.tail[Examples, Rest, A, A](pure)([X] => (op: Examples[X]) => op match
      case Load() => loaded))

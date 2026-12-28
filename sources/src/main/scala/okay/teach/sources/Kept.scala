package okay.teach.sources

import okay.llm.{Ask, Llm, Timing}

import java.nio.file.{Files, Path}
import java.security.MessageDigest

/** A MODEL WHOSE REPLIES ARE KEPT: the same question to the same model is answered from `dir`. A change of the judge is
 * then tried in seconds, on the very replies it was wrong about; only a reply that ended by itself is kept */
final class Kept(model: Llm.Backend, dir: Path) extends Llm.Backend:
  def name: String = model.name
  override def models: Vector[String] = model.models
  def count(ask: Ask): Int = model.count(ask)
  def start(ask: Ask): Llm.Generation =
    val key = MessageDigest.getInstance("SHA-256").digest(s"$name\n$ask".getBytes("UTF-8")).map(b => f"$b%02x").mkString
    val file = dir.resolve(s"$key.txt")
    if Files.exists(file) then new Llm.Generation:
      private val said = Iterator(Files.readString(file))
      def next(): Option[String] = said.nextOption()
      val text: String = Files.readString(file)
      def timing: Timing = Timing(0, 0, 0, 0)
      def byStop: Boolean = true
      def close(): Unit = ()
    else
      val g = model.start(ask)
      new Llm.Generation:
        def next(): Option[String] =
          val piece = g.next()
          if piece.isEmpty && g.byStop then { Files.createDirectories(dir); Files.writeString(file, g.text) }
          piece
        def text: String = g.text
        def timing: Timing = g.timing
        def byStop: Boolean = g.byStop
        def close(): Unit = g.close()

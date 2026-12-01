package okay.teach.domains

import okay.teach.Teacher
import okay.teach.mlx.OnGpu

import java.nio.file.{Files, Path}

/**
 * A SMALL WRITER (SPRINT T26, specs/teach.md §7.19): Qwen3-4B + LoRA taught the 35B's questions — each `--- lang`
 * block of a replies file (what `Teach.write` keeps beside its cases) beside the task that asked for it, rebuilt
 * (`Teacher.task`: the domain's words, the meaning's passage, the language, n). Served by okay-mlx as
 * `<repo>+<name>` and used as `WRITER_MODEL`, it writes where the 35B wrote.
 */
object Writer:
  val model = "mlx-community/Qwen3-4B-4bit"

  /** a replies file's blocks: (the meaning's words, the language, the reply), in the order written */
  def blocks(text: String): Vector[(String, String, String)] =
    val out = Vector.newBuilder[(String, String, String)]
    var meaning = ""; var lang = ""; val body = StringBuilder(); var open = false
    def flush(): Unit =
      if open then out += ((meaning, lang, body.toString.trim))
      body.setLength(0)
      open = false
    text.linesIterator.foreach { l =>
      if l.startsWith("=== ") then { flush(); meaning = l.drop(4).trim }
      else if l.startsWith("--- ") then { flush(); lang = l.drop(4).trim; open = true }
      else if open then body.append(l).append('\n') }
    flush()
    out.result()

  /** n of a replies file: `…-n<k>.jsonl.replies.txt`, else the most lines a block has */
  def asked(file: Path, bs: Vector[(String, String, String)]): Int =
    """-n(\d+)\.""".r.findFirstMatchIn(file.getFileName.toString).map(_.group(1).toInt)
      .getOrElse(bs.map(b => Teacher.parse(b._3).size).maxOption.getOrElse(1))

  /** (task, reply) for each block, the task rebuilt as `Teacher.write` asked it */
  def examples[D, T](t: Taught[D, T], file: Path): Vector[(String, String)] =
    val bs = blocks(Files.readString(file))
    val n = asked(file, bs)
    bs.groupBy(_._1).toVector.flatMap { (words, mine) =>
      val m = t.read(words)
      val jobs = for p <- t.domain.passages(t.data, m); lang <- t.domain.languages yield (p, lang)
      // the blocks of a meaning follow its jobs' order (passages × languages)
      jobs.zip(mine).collect { case ((p, lang), (_, l, reply)) if l == lang && reply.nonEmpty =>
        (Teacher.task(t.domain, n, t.about, p, lang), reply) } }

  /** `writer-train <out> <epochs> <domain> <replies.txt> [<domain> <replies.txt>…]` */
  def train(out: Path, epochs: Int, pairs: Seq[(Taught[?, ?], Path)]): Unit =
    val all = pairs.toVector.flatMap((t, f) => examples(t, f))
    println(s"${all.size} tasks with the 35B's replies")
    OnGpu.trainText(all, model, out, epochs)

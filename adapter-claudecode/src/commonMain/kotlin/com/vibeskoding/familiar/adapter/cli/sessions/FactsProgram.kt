package com.vibeskoding.familiar.adapter.cli.sessions

/** Between the working folders of one conversation in a fact line; a JSON text never holds it unescaped. */
internal const val FOLDER_SEPARATOR: Char = '\u001f'

/**
 * The awk program that turns the start and the end of each conversation file into one short line, so that only facts
 * and never a conversation cross the network. It reads, for each file, a line `\001<time> TAB <size> TAB <path>`, the
 * first part of the file, a line `\002`, and the last part. It prints
 * `S TAB time TAB path TAB folders TAB own title TAB agent's title TAB first prompt TAB fork source TAB end`.
 *
 * Titles, folders and the prompt are the raw JSON text between its quotes; the phone decodes them. A key inside a JSON
 * text has escaped quotes, so `"key":"` matches only a real key. A line that is cut at either end is skipped. Every
 * text is cut at a fixed number of bytes, so one line stays short whatever the file holds. O(bytes read).
 */
internal val FACTS_PROGRAM: String = """
    function value(line, key, longest,   at, rest, from, quote, back) {
      at = index(line, "\"" key "\":\"")
      if (!at) return ""
      rest = substr(line, at + length(key) + 4, longest)
      from = 0
      while ((quote = index(substr(rest, from + 1), "\"")) > 0) {
        from += quote
        for (back = from - 1; back > 0 && substr(rest, back, 1) == "\\"; back--);
        if ((from - 1 - back) % 2 == 0) return substr(rest, 1, from - 1)
      }
      return rest
    }
    function person_text(line,   at, rest) {
      if (index(line, "\"content\":\"")) return value(line, "content", 800)
      at = index(line, "\"content\":[{\"type\":\"text\",")
      if (!at) return ""
      rest = substr(line, at)
      return value(rest, "text", 800)
    }
    function put() {
      if (!open) return
      print "S", time, path, folders, own, given, prompt, source, end
      open = 0
    }
    function start(header,   part) {
      put()
      split(header, part, "\t")
      time = part[1]; path = part[3]
      self = path; sub(/^.*\//, "", self); sub(/\.jsonl$/, "", self)
      split("", seen)
      count = 0; folders = own = given = prompt = source = end = ""
      open = 1; tail = 0; skip = 0
    }
    function head_facts(line,   folder, at, id) {
      folder = value(line, "cwd", 4200)
      if (folder != "" && !(folder in seen) && count < 8) {
        seen[folder] = 1
        folders = count++ ? folders "\037" folder : folder
      }
      at = index(line, "\"forkedFrom\":{")
      if (at) { id = value(substr(line, at), "sessionId", 200); if (id != "" && id != self) source = id }
    }
    function turn(line,   by_person, by_agent, text) {
      by_person = index(line, "\"type\":\"user\"")
      by_agent = index(line, "\"type\":\"assistant\"")
      if (!by_person && !by_agent) return
      if (index(line, "\"isSidechain\":true") || index(line, "\"isMeta\":true")) return
      if (by_agent && (!by_person || by_agent < by_person)) {
        if (index(line, "\"isApiErrorMessage\":true")) end = "failed"
        else if (!index(line, "\"type\":\"tool_use\"")) end = "done"
        else if (index(line, "\"name\":\"AskUserQuestion\"")) end = "waiting"
        else if (index(line, "\"name\":\"ExitPlanMode\"")) end = "waiting"
        else end = "failed"
        return
      }
      text = person_text(line)
      if (text ~ /^<(command-|local-command)/) return
      if (text == "[Request interrupted by user]" || text == "[Request interrupted by user for tool use]") {
        end = "interrupted"; return
      }
      end = "failed"
      if (prompt == "" && !tail && !index(line, "\"isCompactSummary\":true")) prompt = text
    }
    BEGIN { FS = "\n"; OFS = "\t" }
    substr($0, 1, 1) == "\001" { start(substr($0, 2)); next }
    $0 == "\002" { tail = 1; skip = 1; next }
    skip { skip = 0; next }
    substr($0, 1, 1) != "{" || substr($0, length($0)) != "}" { next }
    {
      if (!tail) head_facts($0)
      if (index($0, "\"type\":\"custom-title\"")) own = value($0, "customTitle", 800)
      else if (index($0, "\"type\":\"ai-title\"")) given = value($0, "aiTitle", 800)
      else turn($0)
    }
    END { put() }
""".trimIndent()

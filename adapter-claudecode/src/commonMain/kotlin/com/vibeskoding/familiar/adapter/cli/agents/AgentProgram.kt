package com.vibeskoding.familiar.adapter.cli.agents

/** The first characters of a fact line and of the lines that end a round. */
internal const val FACTS_MARK: String = "G"
internal const val ROUND_MARK: String = "R"

/** Between two calls in a fact line; the id of a call never holds it. */
internal const val CALL_SEPARATOR: Char = ' '

/**
 * Longest text of a fact line, in bytes. Each is one line on the screen, so more would only cost mobile data each time
 * the agent does something; the whole text is read when the agent is opened.
 */
private const val LONGEST_TEXT = 300

/** Longest name or id that is looked for: a longer one is damaged. */
private const val LONGEST_NAME = 200

/**
 * The awk program that turns what the files of agents gained into one short line each, so that only facts cross the
 * network. For each file it reads a line `\001<file> TAB <size> TAB <start> TAB <path>`, a line `\003<facts file>`,
 * the bytes from `start` to `size`, and `\002` right after the last of them. It prints the fields of [AgentLine].
 *
 * Texts are the raw JSON between quotes; the phone decodes them. A key inside a JSON text has escaped quotes, so
 * `"key":"` matches only a real key. A last line that is still being written is left for the next round: the
 * printed end lies before it. `api-request-blob` lines repeat the whole conversation and are passed over.
 * O(bytes read), and O(1) memory beside the longest line.
 */
internal val AGENT_PROGRAM: String = """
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
    function amount(line, key,   at, digits) {
      at = index(line, "\"" key "\":")
      if (!at) return 0
      digits = substr(line, at + length(key) + 3, 12)
      sub(/[^0-9].*/, "", digits)
      return digits + 0
    }
    function target(call,   i, found) {
      for (i = 1; i <= fields; i++) {
        found = value(call, field[i], $LONGEST_TEXT)
        if (found != "") return found
      }
      return ""
    }
    function calls(line,   at, left, id) {
      left = line
      while ((at = index(left, "\"type\":\"tool_use\"")) > 0) {
        left = substr(left, at + 17)
        id = value(left, "id", $LONGEST_NAME)
        name = value(left, "name", $LONGEST_NAME)
        if (name == "SubagentHandback") { end = "done"; return }
        tools++
        said = target(left)
        if (name == "Agent" || name == "Task") started = started ? started " " id : id
        end = ""
      }
    }
    function by_agent(line,   reason, found, sum) {
      if (index(line, "\"isApiErrorMessage\":true")) { end = "failed"; return }
      found = value(line, "model", $LONGEST_NAME)
      if (found != "" && found != "<synthetic>") model = found
      sum = amount(line, "input_tokens") + amount(line, "cache_creation_input_tokens")
      sum += amount(line, "cache_read_input_tokens") + amount(line, "output_tokens")
      if (sum) tokens = sum
      if (index(line, "\"type\":\"tool_use\"")) { calls(line); return }
      reason = value(line, "stop_reason", $LONGEST_NAME)
      end = (reason == "" || reason == "tool_use" || reason == "pause_turn") ? "" : "done"
      if (!index(line, "\"type\":\"text\"")) return
      name = ""
      said = value(line, "text", $LONGEST_TEXT)
    }
    function by_person(line) {
      if (index(line, "[Request interrupted by user")) { end = "stopped"; return }
      if (end != "done" || name != "SubagentHandback") end = ""
      if (prompt != "" || index(line, "\"isMeta\":true")) return
      prompt = value(line, "content", $LONGEST_TEXT)
      if (prompt == "") prompt = value(line, "text", $LONGEST_TEXT)
    }
    function facts(line,   person, agent, at) {
      person = index(line, "\"type\":\"user\"")
      agent = index(line, "\"type\":\"assistant\"")
      if (!person && !agent) return
      at = value(line, "timestamp", 40)
      if (at != "") { if (first == "") first = at; last = at }
      if (agent && (!person || agent < person)) by_agent(line); else by_person(line)
    }
    function begin(header) {
      split(header, part, "\t")
      about = first = last = model = tokens = end = name = said = started = prompt = ""
      tools = 0
    }
    function finish(left) {
      print "$FACTS_MARK", part[1], part[2], part[3], part[2] - left, part[4], about, first, last, tools, tokens, model, end, name, said, started, prompt
    }
    BEGIN {
      FS = "\n"; OFS = "\t"
      fields = split("command file_path notebook_path path pattern query url description prompt", field, " ")
    }
    substr($0, 1, 1) == "\001" { begin(substr($0, 2)); next }
    substr($0, 1, 1) == "\003" { about = substr($0, 2); next }
    substr($0, length($0)) == "\002" { finish(length($0) - 1); next }
    substr($0, 1, 26) == "{\"type\":\"api-request-blob\"" { next }
    substr($0, 1, 1) == "{" { facts($0) }
""".trimIndent()

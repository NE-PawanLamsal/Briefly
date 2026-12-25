// Turns each short instruction into a full ticket and writes the prompt log.
// Claude Code runs this file by itself (see .claude/settings.json).
//
//   "M2.1: add mock mode"  -> new ticket, and 2.1 becomes the active milestone
//   "Finish milestone M2.1" -> the same, because the sentence clearly starts that milestone
//   "also add a test"      -> current instruction, still in milestone 2.1
//   "reuse the setup from M1.0" -> stopped with a question, because the milestone is unclear
//
// Log: docs/milestones/M2.md. Main prompt versions: docs/milestones/main-prompts/.

const fs = require("fs");
const path = require("path");
const crypto = require("crypto");

const root = process.env.CLAUDE_PROJECT_DIR || process.cwd();
const stateDir = path.join(root, ".claude", "ticket-state"); // not committed
const logDir = path.join(root, "docs", "milestones");
const milestoneFile = path.join(stateDir, "milestone.txt");

const read = (file) => (fs.existsSync(file) ? fs.readFileSync(file, "utf8") : "");
const reply = (json) => process.stdout.write(JSON.stringify(json));

function timestamp() {
  const d = new Date();
  const p = (n) => String(Math.abs(n)).padStart(2, "0");
  const offset = -d.getTimezoneOffset();
  return (
    `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ` +
    `${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())} ` +
    `${offset < 0 ? "-" : "+"}${p(Math.trunc(offset / 60))}:${p(offset % 60)}`
  );
}

// Course rule: no code in the log. Also hides Google API keys pasted by accident.
function mask(text) {
  return text
    .replace(/^[ \t]*(`{3,}|~{3,})[^\n]*\n[\s\S]*?(^[ \t]*\1[`~]*[ \t]*$|$(?![\s\S]))/gm, "##CODE##")
    .replace(/(`+)(?!`)[^\n]*?[^`\n]\1(?!`)/g, "##CODE##")
    .replace(/AIza[\w-]{30,}/g, "[REMOVED KEY]");
}

// Keeps a copy of each main prompt version (CLAUDE.md with its @imports filled in),
// so the log shows which one was in use.
function mainPromptVersion() {
  const text = read(path.join(root, "CLAUDE.md")).replace(/^@(\S+)[ \t]*\r?$/gm, (line, file) => read(path.join(root, file)) || line);
  const version = crypto.createHash("sha256").update(text).digest("hex").slice(0, 7);
  const copy = path.join(logDir, "main-prompts", `${version}.md`);
  if (!fs.existsSync(copy)) {
    fs.mkdirSync(path.dirname(copy), { recursive: true });
    fs.writeFileSync(copy, text);
  }
  return version;
}

// Finds the milestone for a typed instruction. "unclear" lists IDs the script will not guess about.
function findMilestone(typed, active) {
  const prefix = typed.match(/^\s*(?:M?(\d+\.\d+)|M(\d+))\s*[:–-]\s*([\s\S]+)$/i);
  if (prefix) return { id: prefix[1] || prefix[2], instruction: prefix[3].trim(), isNew: true };

  const own = typed.replace(/<pasted_content[\s\S]*?<\/pasted_content[^>]*>/g, "");
  const mentions = own.matchAll(/\b(?:milestone\s+M?|M)(\d+(?:\.\d+)?)\b(?!\.md)/gi);
  const ids = [...new Set([...mentions].map((m) => m[1]))];
  const instruction = typed.trim();
  if (ids.every((id) => id === active)) return { id: active, instruction, isNew: false };

  const starts =
    /^\s*(?:please\s+|now\s+|let'?s\s+)*(?:start|begin|do|build|implement|continue|finish|complete|work\s+on|switch\s+to|move\s+(?:on\s+)?to)\s+(?:with\s+|on\s+)?(?:the\s+)?(?:milestone\s+M?|M)\d/i;
  if (ids.length === 1 && starts.test(own)) return { id: ids[0], instruction, isNew: true };
  return { unclear: ids };
}

function buildTicket(id, instruction, isNew) {
  const intro = isNew
    ? `You are assigned a new ticket in milestone ${id} by Pawan, the project manager. The ticket asks you to do the following:`
    : `You are still working in milestone ${id}. Your current instruction from Pawan, the project manager, is the following:`;
  // Claude Code limits added text to 10,000 characters, so long pastes are not repeated.
  const body = instruction.length > 6000 ? "(the full text of Pawan's message)" : instruction;
  return (
    `${intro}\n\n"${body}"\n\n` +
    `The main prompt in CLAUDE.md (version ${mainPromptVersion()}) applies: its roles, rules, way of working and hand-over format. ` +
    `The definition of done for ${id} is in docs/timeline.md.`
  );
}

function onPrompt(input, pendingFile) {
  const typed = input.prompt || "";
  const automatic = /^\s*<(?!pasted_content)/.test(typed); // e.g. a background task reporting back
  const command = /^\s*\//.test(typed);
  const active = read(milestoneFile).trim();
  const found = automatic || command ? { id: active } : findMilestone(typed, active);

  if (found.unclear) {
    const names = found.unclear.map((x) => `M${x}`).join(" and ");
    const stay = active ? `, or with "M${active}:" to stay in the current milestone` : "";
    return reply({
      decision: "block",
      reason: `Not sent yet: you mention ${names}, but the ${active ? `active milestone is M${active}` : "active milestone is not set"}. Send it again starting with the milestone it belongs to, for example "M${found.unclear.find((x) => x !== active)}:"${stay}.`,
    });
  }
  const { id, instruction, isNew } = found;

  if (!id) {
    if (automatic) return;
    return reply({
      decision: "block",
      reason: "No milestone is set yet. Start your instruction with its ID, for example: M2.0: create the service skeletons",
    });
  }

  fs.mkdirSync(stateDir, { recursive: true });
  if (isNew) fs.writeFileSync(milestoneFile, id);

  const ticket = automatic || command ? "" : buildTicket(id, instruction, isNew);
  let logged = ticket || typed;
  if (ticket.includes("(the full text of Pawan's message)")) logged = `${ticket}\n\nPawan's message:\n${typed}`;
  if (automatic) logged = "[Automatic message from Claude Code, not typed by the developer]";

  const pending = JSON.parse(read(pendingFile) || "[]");
  pending.push({ time: timestamp(), id, prompt: logged });
  fs.writeFileSync(pendingFile, JSON.stringify(pending));

  if (ticket) reply({ hookSpecificOutput: { hookEventName: "UserPromptSubmit", additionalContext: ticket } });
}

function onEnd(input, pendingFile) {
  const pending = JSON.parse(read(pendingFile) || "[]");
  if (!pending.length) return;
  const output = {
    Stop: input.last_assistant_message || "[No text response]",
    StopFailure: `[No response, error: ${input.last_assistant_message || input.error}]`,
    Interrupt: "[Interrupted by the developer before the final response]",
    SessionEnd: "[Session closed before the final response]",
  }[input.hook_event_name];

  fs.mkdirSync(logDir, { recursive: true });
  pending.forEach((p, i) => {
    const text = i === pending.length - 1 ? output : "[Answered together with the next entry]";
    const entry = `[${p.time}] MID: ##${p.id}##, Prompt: ##${mask(p.prompt)}##, Output: ##${mask(text)}##\n\n`;
    const file = path.join(logDir, `M${p.id.split(".")[0]}.md`);
    fs.appendFileSync(file, entry);
    if (!read(file).endsWith(entry)) throw new Error(`entry missing in ${file}`);
  });
  fs.rmSync(pendingFile);
}

try {
  const input = JSON.parse(fs.readFileSync(0, "utf8"));
  const pendingFile = path.join(stateDir, `${input.session_id}.json`);
  if (input.hook_event_name === "UserPromptSubmit") onPrompt(input, pendingFile);
  else onEnd(input, pendingFile);
} catch (error) {
  reply({ systemMessage: `Prompt log problem, this entry may be missing: ${error.message}` });
}

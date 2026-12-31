"""A stand-in for the AI: speaks the OpenAI and the Claude format, follows a script, answers at once and costs nothing.

A script is a function that gets the conversation and returns what the AI does next: a list of (tool, input), or text to finish.
"""
import base64
import http.server
import json
import re
import threading
import time

KEY = "right-key"


class Failure(Exception):
    def __init__(self, status, body):
        super().__init__(status)
        self.status, self.body = status, body


class Talk:
    """The conversation so far, the same for both formats."""

    def __init__(self, request, is_claude):
        self.turn = sum(m["role"] == "assistant" for m in request["messages"])
        self.results, self.pictures, self.request = [], [], request
        for message in request["messages"]:
            content = message.get("content")
            if message["role"] == "tool":
                self.results.append(content)
            for part in content if isinstance(content, list) else []:
                if part["type"] == "tool_result":
                    self.results.append(("Failed: " if part["is_error"] else "") + part["content"][0]["text"])
                    self.pictures += [base64.b64decode(p["source"]["data"]) for p in part["content"] if p["type"] == "image"]
                if part["type"] == "image_url":
                    self.pictures.append(base64.b64decode(part["image_url"]["url"].split(",", 1)[1]))

    def last(self):
        return self.results[-1] if self.results else ""

    def id(self, pattern):
        for result in reversed(self.results):
            for line in result.splitlines():
                if found := re.match(r"\[(\d+)\] " + pattern, line):
                    return int(found.group(1))
        raise Failure(400, {"error": {"message": f"script: nothing like {pattern} in {' / '.join(self.last().splitlines())[:400]}"}})


class FakeAi:
    def __init__(self, port):
        self.script, self.requests, self.counter = None, [], 0
        fake = self

        class Handler(http.server.BaseHTTPRequestHandler):
            # Keeps connections open for a moment and then drops them, as real servers do.
            protocol_version = "HTTP/1.1"
            timeout = 1

            def log_message(self, *_):
                pass

            def key(self):
                return self.headers.get("x-api-key") or self.headers.get("Authorization", "").removeprefix("Bearer ")

            def reply(self, status, body):
                data = body if isinstance(body, bytes) else json.dumps(body).encode()
                self.send_response(status)
                self.send_header("Content-Type", "application/json")
                self.send_header("Content-Length", str(len(data)))
                self.end_headers()
                self.wfile.write(data)

            def do_GET(self):
                if self.key() != KEY:
                    return self.reply(401, {"error": {"message": "bad key"}})
                self.reply(200, {"data": [{"id": "test-model"}, {"id": "test-model-tts"}, {"id": "other-model"}]})

            def do_POST(self):
                request = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
                is_claude = self.path.endswith("/messages")
                fake.requests.append((self.path, request))
                try:
                    if self.key() != KEY:
                        raise Failure(401, {"error": {"message": "bad key"}})
                    self.reply(200, fake.answer(Talk(request, is_claude), is_claude))
                except Failure as failure:
                    self.reply(failure.status, failure.body)
                except (BrokenPipeError, ConnectionResetError):
                    pass

        self.server = http.server.ThreadingHTTPServer(("127.0.0.1", port), Handler)
        threading.Thread(target=self.server.serve_forever, daemon=True).start()

    def answer(self, talk, is_claude):
        move = self.script(talk)
        text, calls = (move, []) if isinstance(move, str) else ("", move)
        named = []
        for tool, given in calls:
            self.counter += 1
            named.append((f"call_{self.counter}", tool, given))
        if is_claude:
            content = [{"type": "thinking", "thinking": "", "signature": f"sig{self.counter}"}]
            content += [{"type": "text", "text": text}] if text else []
            content += [{"type": "tool_use", "id": i, "name": n, "input": g} for i, n, g in named]
            return {"role": "assistant", "content": content, "stop_reason": "tool_use" if named else "end_turn"}
        tools = [{"id": i, "type": "function", "function": {"name": n, "arguments": g if isinstance(g, str) else json.dumps(g)}} for i, n, g in named]
        message = {"role": "assistant", "content": text or None}
        if tools:
            message["tool_calls"] = tools
        return {"choices": [{"message": message, "finish_reason": "tool_calls" if tools else "stop"}]}


def slow(seconds, move):
    time.sleep(seconds)
    return move

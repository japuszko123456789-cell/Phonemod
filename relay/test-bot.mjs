const url = "ws://127.0.0.1:8787/?key=test&room=local&id=00000000-0000-0000-0000-000000000b07&name=TestBot";
function connect() {
  const ws = new WebSocket(url);
  ws.binaryType = "arraybuffer";
  ws.onmessage = (e) => {
    if (typeof e.data !== "string") return;
    const m = JSON.parse(e.data);
    if (m.t === "msg") {
      ws.send(JSON.stringify({ t: "msg", to: m.from, text: "You said: " + m.text }));
      if (m.text === "call me") ws.send(JSON.stringify({ t: "call", to: m.from }));
    }
  };
  ws.onclose = () => setTimeout(connect, 1000);
}
connect();

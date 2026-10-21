"""FoodLens local frontend demo, Python standard library only."""
import argparse
import functools
import threading
import webbrowser
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

parser = argparse.ArgumentParser()
parser.add_argument('--port', type=int, default=8767)
parser.add_argument('--open', action='store_true', dest='open_browser')
args = parser.parse_args()
root = Path(__file__).resolve().parent
handler = functools.partial(SimpleHTTPRequestHandler, directory=str(root.parent))
server = ThreadingHTTPServer(('127.0.0.1', args.port), handler)
url = f'http://127.0.0.1:{args.port}/food-discovery-demo/'
print(f'FoodLens demo: {url}', flush=True)
print('Press Ctrl+C to stop.', flush=True)
if args.open_browser:
    threading.Timer(.5, lambda: webbrowser.open(url)).start()
try:
    server.serve_forever()
except KeyboardInterrupt:
    pass
finally:
    server.server_close()

import urllib.request
import json

url = "http://localhost:8080/api/auth/login"
data = {
    "email": "admin@warehouse.vn",
    "password": "123456" # let's test common passwords or see what happens
}

req = urllib.request.Request(url, data=json.dumps(data).encode('utf-8'), headers={'Content-Type': 'application/json'})

try:
    with urllib.request.urlopen(req) as response:
        res_body = response.read().decode('utf-8')
        print("Success:", res_body)
except urllib.error.HTTPError as e:
    print(f"HTTP Error {e.code}: {e.read().decode('utf-8')}")
except Exception as e:
    print(f"Error: {e}")

import unittest
from types import SimpleNamespace
from unittest.mock import patch

from fastapi.testclient import TestClient

from main import app


class FakeCompletions:
    def __init__(self, content):
        self.content = content

    async def create(self, **_kwargs):
        return SimpleNamespace(choices=[SimpleNamespace(message=SimpleNamespace(content=self.content))])


class FoodApiTests(unittest.TestCase):
    def setUp(self):
        self.client = TestClient(app)
        self.jpeg = {"image": ("capture.jpg", b"\xff\xd8\xff\xd9", "image/jpeg")}

    def test_ping(self):
        response = self.client.get("/ping")
        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.json(), {"status": "ok"})

    def test_missing_image_is_4xx_json(self):
        response = self.client.post("/v1/food/analyze")
        self.assertEqual(response.status_code, 422)
        self.assertEqual(response.headers["content-type"].split(";")[0], "application/json")

    def test_rejects_non_jpeg(self):
        response = self.client.post("/v1/food/analyze", files={"image": ("x.png", b"png", "image/png")})
        self.assertEqual(response.status_code, 415)

    def test_food_response(self):
        content = '{"isFood":true,"status":"success","foodName":"김치찌개","recipe":"끓여 드세요.","ttsText":"김치찌개입니다."}'
        fake = SimpleNamespace(chat=SimpleNamespace(completions=FakeCompletions(content)))
        with patch("main._client", return_value=fake):
            response = self.client.post("/v1/food/analyze", files=self.jpeg)
        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.json()["status"], "success")

    def test_not_food_response(self):
        fake = SimpleNamespace(chat=SimpleNamespace(completions=FakeCompletions('{"isFood":false,"status":"not_food"}')))
        with patch("main._client", return_value=fake):
            response = self.client.post("/v1/food/analyze", files=self.jpeg)
        self.assertEqual(response.json(), {"isFood": False, "status": "not_food"})

    def test_model_failure_response(self):
        with patch("main._client", side_effect=RuntimeError("unavailable")):
            response = self.client.post("/v1/food/analyze", files=self.jpeg)
        self.assertEqual(response.status_code, 500)
        self.assertEqual(response.json(), {"isFood": False, "status": "failed"})


if __name__ == "__main__":
    unittest.main()

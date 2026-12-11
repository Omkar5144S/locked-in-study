import { SarvamAIClient } from "sarvamai";

const apiKey = process.env.SARVAM_API_KEY;
if (!apiKey) {
    throw new Error(
        "SARVAM_API_KEY is not set. Paste your key into .env, then run:\n  node --env-file=.env sarvam-chat.mjs"
    );
}

const client = new SarvamAIClient({ apiSubscriptionKey: apiKey });

const response = await client.chat.completionsV2({
    model: "glm5.3",
    messages: [{ role: "user", content: "Hello, Sarvam! Reply with one short sentence." }],
    max_tokens: 200,
});

console.log(response.choices[0].message.content);

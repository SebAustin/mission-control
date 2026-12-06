# The app calls Claude only through our own proxy

The APK never talks to the Anthropic API directly. It calls a single proxy function we host, which holds the API key, enforces a per-device daily limit, and selects the model. The APK is published to judges and must stay installable until winners are announced, so a key compiled into it could be extracted and abused. The proxy also lets us switch model or provider (for example, to use program AI credits) without rebuilding the APK. The cost is one extra network hop and a small backend to keep running through the judging period.

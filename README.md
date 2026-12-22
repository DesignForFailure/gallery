<!-- Modified by DesignForFailure, 2026: license badge and license section. -->
# Gallery Fork (unofficial fork of Google AI Edge Gallery)

[![License](https://img.shields.io/badge/License-AGPL--3.0--or--later%20AND%20Apache--2.0-blue.svg)](LICENSE)

> **This is an unofficial fork. It is not made, endorsed, supported or distributed by Google.**
> It is based on [Google AI Edge Gallery](https://github.com/google-ai-edge/gallery) (Google LLC, Apache-2.0). Google's names, logos and app-store listings belong to Google and do not refer to this fork; its Terms of Service and Privacy Policy do not cover this app. The name and icon shown here are placeholders until the owner picks a product name (see [DEVELOPMENT.md](DEVELOPMENT.md), "Product name").

An Android app for running open-source large language models (Gemma, Qwen, Phi and others) on your own phone with [LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM). Chat, ask about images, transcribe audio, try prompts and agent skills against a model that runs on the device.

This fork adds a persistent global "LLM memory" text that is added to the system instruction of the chats, and a thinking-mode toggle that does not reload the model.

## Installing

There is no store listing and no published release of this fork yet. Build the APK yourself from this repository: [DEVELOPMENT.md](DEVELOPMENT.md) lists the prerequisites and commands. A release APK built from this tree is signed with the Android debug key unless you configure your own key (see DEVELOPMENT.md, "Signing").

## ✨ Core Features

* **Agent Skills**: Transform your LLM from a conversationalist into a proactive assistant. Use the Agent Skills tile to augment model capabilities with tools like Wikipedia for fact-grounding, interactive maps, and rich visual summary cards. You can even load modular skills from a URL or browse community contributions on GitHub Discussions.

* **AI Chat with Thinking Mode**: Engage in fluid, multi-turn conversations and toggle the new Thinking Mode to peek "under the hood." This feature allows you to see the model’s step-by-step reasoning process, which is perfect for understanding complex problem-solving. Note: Thinking Mode currently works with supported models, starting with the Gemma 4 family.

* **Ask Image**: Use multimodal power to identify objects, solve visual puzzles, or get detailed descriptions using your device’s camera or photo gallery.

* **Audio Scribe**: Transcribe and translate voice recordings into text in real-time using high-efficiency on-device language models.

* **Prompt Lab**: A dedicated workspace to test different prompts and single-turn use cases with granular control over model parameters like temperature and top-k.

* **Mobile Actions**: Unlock offline device controls and automated tasks powered entirely by a finetune of FunctionGemma 270m.

* **Tiny Garden**: A fun, experimental mini-game that uses natural language to plant and harvest a virtual garden using a finetune of FunctionGemma 270m.

* **Model Management & Benchmark**: Gallery is a flexible sandbox for a wide variety of open-source models. Easily download models from the list or load your own custom models. Manage your model library effortlessly and run benchmark tests to understand exactly how each model performs on your specific hardware.

* **On-device inference**: The models run on your phone, and prompts and images are not sent to a model server. See "Privacy and network use" below for what the app does contact.

## 🏁 Get Started

1. **Check OS requirement**: Android 12 (API 31) and up.
2. **Build and install the APK**: follow [DEVELOPMENT.md](DEVELOPMENT.md).
3. **Download a model** inside the app. Models are downloaded from Hugging Face when you ask for them; some (Gemma) need you to accept their terms and sign in. The model files are not part of this repository or the APK.

## 🔒 Privacy and network use

Inference runs on the device and no model server sees your prompts. The app is not network-free, though:

* It downloads models from Hugging Face when you pick them (an access token is used for gated models). The model list comes from the upstream repository's `main` branch on raw.githubusercontent.com.
* It asks the GitHub API for the latest release of this fork's repository when it is opened.
* Skills and MCP servers you enable can contact their own hosts, and built-in skills load scripts from public CDNs.
* The APK still contains Google's Firebase Analytics and Firebase Cloud Messaging libraries (inherited from upstream). They stay inactive unless the person who builds the app supplies a `google-services.json`; this repository does not contain one, so builds from it do not send analytics.
* Hugging Face tokens, per-skill secrets and the LLM memory are stored on the device without encryption in the app's private storage. They are excluded from Android backup and device transfer.
* The merged manifest requests more permissions than the app uses day to day (camera, microphone, calendar, notifications, and others inherited from the libraries). Calendar access is only used when you ask the agent to use a calendar skill.

There is no privacy policy beyond this section; the app has no accounts and no server of its own.

## 🛠️ Technology Highlights

*   **Google AI Edge:** Core APIs and tools for on-device ML (a Google library, used as a dependency).
*   **LiteRT:** Lightweight runtime for optimized model execution.
*   **Hugging Face Integration:** For model discovery and download.

## ⌨️ Development

Check out the [development notes](DEVELOPMENT.md) for instructions about how to build the app locally.

## 🤝 Feedback

This is an **experimental Beta release**, and your input is crucial!

Issues are not enabled on this fork. For problems in code that comes from upstream, see the [upstream project](https://github.com/google-ai-edge/gallery); do not expect Google to support this fork.

## 📄 License

This repository is a fork of [google-ai-edge/gallery](https://github.com/google-ai-edge/gallery) and is distributed under two sets of terms that apply to different parts.

Copyright 2026 DesignForFailure (changes and additions made in this fork).
Copyright Google LLC and the upstream contributors (everything that comes from upstream).

The fork as a whole is licensed under the GNU Affero General Public License, version 3 or (at your option) any later version.

SPDX license expression: AGPL-3.0-or-later AND Apache-2.0

The portions that come from upstream unchanged remain available under the Apache License, Version 2.0, with their original copyright and license notices. Files the fork added are AGPL-3.0-or-later. Upstream files the fork modified are under both licenses and carry a "Modified by" line below their original header. A few bundled assets (the piano samples, the Nunito fonts, the 04b03 font) have their own terms, and the Tiny Garden art and audio carry the game's own credits (a paid graphics pack and CC0 sounds), and their redistribution terms are not verified (see NOTICE).

*   [LICENSE](LICENSE): the AGPL-3.0 text.
*   [NOTICE](NOTICE): origin of the fork, third-party material and an additional permission under section 7 of the AGPL that allows the app to be combined with Google's proprietary Android libraries (Google Play services, Firebase and ML Kit; LiteRT is also named) and conveyed. It applies only to the AGPL-licensed parts and does not change the Apache-2.0 terms of upstream code.
*   [LICENSE-APACHE-2.0](LICENSE-APACHE-2.0): upstream's license text, unchanged.
*   [REUSE.toml](REUSE.toml): the license and copyright of every file; the texts are in [LICENSES/](LICENSES).
*   [NOTICE](NOTICE): upstream attribution, a summary of what this fork changed, and third-party notices.

Versions of this fork published before this change were published under upstream's license (Apache-2.0) and keep those terms. Check compliance with `uvx reuse lint`.

The list of modified upstream files in `REUSE.toml` is generated: `python3 scripts/check_upstream_licensing.py` compares file contents with the upstream commit recorded in [UPSTREAM_BASELINE.toml](UPSTREAM_BASELINE.toml) and fails when a file is mislabelled (CI runs it on pull requests). After you edit an upstream file, add the "Modified by" line below its Google header and run the script with `--fix`.

### After merging from upstream

1. Fetch upstream and start the merge without committing it: `git fetch upstream`, then `git merge --no-commit upstream/main`. Resolve conflicts and stage the resolved files (`git add`).
2. Look for new third-party files that came in with the merge (fonts, sounds, images, bundled libraries): `git diff --name-status --diff-filter=A <old baseline commit> <new upstream commit>`. A file that is not covered by an annotation of its own falls to the upstream catch-all license, so give each one the annotation of its real license in the hand-written part of `REUSE.toml` (or list it under `exempt` in `UPSTREAM_BASELINE.toml` when it carries its own third-party license).
3. Set `commit` in `UPSTREAM_BASELINE.toml` to the upstream commit you merged (the full 40-character hash).
4. Run `python3 scripts/check_upstream_licensing.py --fix` and read the diff of `REUSE.toml`: files that became identical to upstream drop out of the list, newly differing files are added. The check reads the git index, not the working tree: stage every change first (`git add -A`). It warns about tracked files with unstaged edits and stops with exit status 2 while conflicts are unresolved.
5. Add a `Modified by DesignForFailure, <year>: ...` line below the Google header of every file the script reports without one. Never change Google's header.
6. Run `python3 scripts/check_upstream_licensing.py` and `uvx reuse lint`; both must pass.
7. Only now commit (`git commit`), so that `UPSTREAM_BASELINE.toml` and `REUSE.toml` are part of the merge commit. If you committed the merge earlier, add them in a follow-up commit.

## 🔗 Useful Links

*   [Upstream project wiki](https://github.com/google-ai-edge/gallery/wiki) (guides for Google's app; this fork differs)
*   [Hugging Face LiteRT Community](https://huggingface.co/litert-community)
*   [LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM)
*   [Google AI Edge Documentation](https://ai.google.dev/edge)

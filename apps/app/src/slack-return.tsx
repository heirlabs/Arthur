// spec/app/slack/index.md, "The web return offers to reopen Heir without carrying the sign-in"
import { Button, EmptyState } from "@repo/ui";
import { Effect } from "effect";
import { createRoot } from "react-dom/client";
import { slackBrowserHelpOpens } from "../gen/app__slack.ts";
import { clearSlackBrowserReturn } from "./platform/slack-oauth.vibe";
import "./main.css";

Effect.runSync(clearSlackBrowserReturn);

const rootElement = document.getElementById("root");
if (!rootElement) throw new Error("Missing #root element");
createRoot(rootElement).render(
  <main className="flex min-h-dvh items-center justify-center bg-background text-foreground">
    <EmptyState title="On your Android phone, go to Slack in Heir and try connecting again.">
      <Button asChild>
        <a href={slackBrowserHelpOpens}>Open Heir</a>
      </Button>
    </EmptyState>
  </main>,
);

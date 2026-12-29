import { useEffect, useState } from "react";
import { ChatBubble } from "../features/assistant";
import { AccountPage, LoadingScreen, type Me, SignInScreen, UnreachableScreen, useSession } from "../features/auth";
import { BooksPage } from "../features/books";
import { CalendarPage } from "../features/calendar";
import { CourseAdminPage, CoursesPage } from "../features/courses";
import { DocumentationPage } from "../features/documentation";
import { EnglishPage, FlashcardPage, ReviewPage } from "../features/english";
import { ExpensePage } from "../features/expense";
import { FbPagesPage } from "../features/fbpages";
import { listProjects, ProjectAdminPage, ProjectPage } from "../features/projects";
import { ReminderBell } from "../features/reminders";
import { TasksPage } from "../features/tasks";
import { useResource } from "../shared/hooks/useResource";
import { PrivacyProvider } from "../shared/privacy";
import { Button, ErrorBanner } from "../shared/ui";
import { calendarTasks } from "./calendarTasks";
import { AppLayout } from "./layout/AppLayout";
import { LearningTabs } from "./layout/LearningTabs";
import { TaskTabs } from "./layout/TaskTabs";
import { projectTasks } from "./projectTasks";
import { PATHS, type Section, useSection } from "./routing";
import { listTaskLinks } from "./taskLinks";

export default function App() {
  const { session, signOut, logoutFailed, retry } = useSession();

  if (session.kind === "loading") return <LoadingScreen />;
  if (session.kind === "unreachable") return <UnreachableScreen onRetry={retry} />;
  if (session.kind === "signed-out") return <SignInScreen expired={session.expired} />;
  return <SignedInApp me={session.me} onSignOut={() => void signOut()} logoutFailed={logoutFailed} />;
}

function SignedInApp({ me, onSignOut, logoutFailed }: { me: Me; onSignOut: () => void; logoutFailed: boolean }) {
  const [section, navigate, search] = useSection();
  // Budget alerts not hidden yet; the app keeps the count so the nav can show a dot.
  const [alertCount, setAlertCount] = useState(0);
  // Raised when the assistant may have changed data: the page loads it again, keeping what it was showing.
  const [version, setVersion] = useState(0);
  // A question a page puts to the assistant; the id tells two presses of the same one apart.
  const [ask, setAsk] = useState<{ id: number; text: string }>();

  // The projects the menu lists; a failed load only leaves the menu without them.
  const projects = useResource(listProjects);
  const reloadProjects = projects.reload;
  useEffect(() => {
    if (version > 0) void reloadProjects();
  }, [version, reloadProjects]);

  // The expense tabs are one screen: moving between them does not cover the figures again.
  const screen = section === "account" || section in PATHS ? section : "expense";

  return (
    <PrivacyProvider scope={screen}>
      <AppLayout me={me} section={section} search={search} projects={Array.isArray(projects.data) ? projects.data : []} alertCount={alertCount} onNavigate={navigate} onSignOut={onSignOut} topbar={<ReminderBell dataVersion={version} />}>
        {logoutFailed && <ErrorBanner>Đăng xuất không thành công, hãy thử lại.</ErrorBanner>}
        {(section === "books" || section === "english" || section === "review" || section === "flashcards" || section === "courses") && <LearningTabs section={section} onNavigate={navigate} />}
        {(section === "today" || section === "tasks") && <TaskTabs section={section} onNavigate={navigate} />}
        {page(section)}
        <ChatBubble ask={ask} onChanged={() => setVersion((v) => v + 1)} />
      </AppLayout>
    </PrivacyProvider>
  );

  function page(current: Section) {
    switch (current) {
      case "documentation":
        return <DocumentationPage />;
      case "today":
        return <TasksPage key="today" today loadLinks={listTaskLinks} dataVersion={version} />;
      case "tasks":
        return <TasksPage key="tasks" openId={new URLSearchParams(window.location.search).get("task") ?? undefined} dataVersion={version} loadLinks={listTaskLinks} />;
      case "fbPages":
        return (
          <FbPagesPage
            search={search}
            onGo={(query) => navigate("fbPages", query)}
            tasks={(id) => <TasksPage fbPageId={id} loadLinks={listTaskLinks} dataVersion={version} />}
            dataVersion={version}
          />
        );
      case "projects":
        return (
          <ProjectPage
            search={search}
            onGo={(query) => navigate("projects", query)}
            onConfigure={() => navigate("projectAdmin")}
            tasks={projectTasks(version)}
            dataVersion={version}
          />
        );
      case "projectAdmin":
        return <ProjectAdminPage onOpen={(id) => navigate("projects", `?project=${id}`)} onChanged={() => void reloadProjects()} />;
      case "books":
        return <BooksPage dataVersion={version} />;
      case "english":
        return <EnglishPage dataVersion={version} />;
      case "review":
        return <ReviewPage dataVersion={version} onOpenEnglish={() => navigate("english")} />;
      case "courses":
        return <CoursesPage
            search={search}
            onGo={(query) => navigate("courses", query)}
            onManage={(id) => navigate("courseAdmin", id ? `?course=${id}` : "")}
            dataVersion={version}
          />;
      case "courseAdmin":
        return <CourseAdminPage search={search} onGo={(query) => navigate("courseAdmin", query)} />;
      case "flashcards":
        return <FlashcardPage dataVersion={version} onOpenEnglish={() => navigate("english")} />;
      case "calendar":
        return (
          <CalendarPage tasks={calendarTasks} onOpenTask={(id) => navigate("tasks", `?task=${encodeURIComponent(id)}`)} dataVersion={version} />
        );
      case "account":
        return (
          <AccountPage
            me={me}
            onSignOut={onSignOut}
            links={
              <>
                <Button
                  href={PATHS.projects}
                  onClick={(e) => {
                    e.preventDefault();
                    navigate("projects");
                  }}
                >
                  Dự án
                </Button>
                <Button
                  href={PATHS.fbPages}
                  onClick={(e) => {
                    e.preventDefault();
                    navigate("fbPages");
                  }}
                >
                  Page Facebook
                </Button>
                <Button
                  href={PATHS.documentation}
                  onClick={(e) => {
                    e.preventDefault();
                    navigate("documentation");
                  }}
                >
                  Tài liệu
                </Button>
              </>
            }
          />
        );
      default:
        return (
          <ExpensePage
            tab={current}
            onTab={navigate}
            onAlerts={setAlertCount}
            onAsk={(text) => setAsk((last) => ({ id: (last?.id ?? 0) + 1, text }))}
            dataVersion={version}
          />
        );
    }
  }
}

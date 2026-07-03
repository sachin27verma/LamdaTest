package com.aiframework.github;

import com.aiframework.config.FrameworkProperties;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.List;

@Slf4j
@Service
public class GitService {

    private final FrameworkProperties.GitProperties gitProps;
    private final FrameworkProperties.GithubProperties githubProps;

    public GitService(FrameworkProperties frameworkProperties) {
        this.gitProps = frameworkProperties.getGit();
        this.githubProps = frameworkProperties.getGithub();
    }

    public void createBranchAndCommit(String branchName, List<String> filePaths, String commitMessage)
            throws GitAPIException {
        File repoDir = new File(gitProps.getRepoPath());

        try (Git git = Git.open(repoDir)) {
            String defaultBranch = gitProps.getDefaultBranch();

            // Checkout default branch first to base our new branch on it
            git.checkout().setName(defaultBranch).call();

            // Create and checkout new branch
            git.checkout().setCreateBranch(true).setName(branchName).call();
            log.info("Created branch: {}", branchName);

            // Stage changed files
            for (String filePath : filePaths) {
                String relative = toRelativePath(repoDir, filePath);
                git.add().addFilepattern(relative).call();
                log.debug("Staged: {}", relative);
            }

            // Commit
            PersonIdent author = new PersonIdent(gitProps.getAuthorName(), gitProps.getAuthorEmail());
            git.commit()
                    .setMessage(commitMessage)
                    .setAuthor(author)
                    .setCommitter(author)
                    .call();
            log.info("Committed: '{}'", commitMessage);

            // Push
            String token = githubProps.getToken();
            if (token != null && !token.isBlank()) {
                git.push()
                        .setRemote("origin")
                        .setCredentialsProvider(new UsernamePasswordCredentialsProvider(token, ""))
                        .call();
                log.info("Pushed branch '{}' to origin", branchName);
            } else {
                log.warn("No GITHUB_TOKEN configured — skipping push");
            }
        } catch (java.io.IOException e) {
            throw new GitAPIException("Failed to open git repository at " + repoDir, e) {};
        }
    }

    private String toRelativePath(File repoDir, String absoluteOrRelative) {
        File file = new File(absoluteOrRelative);
        if (file.isAbsolute()) {
            String repoPath = repoDir.getAbsolutePath();
            String filePath = file.getAbsolutePath();
            if (filePath.startsWith(repoPath)) {
                return filePath.substring(repoPath.length() + 1).replace(File.separatorChar, '/');
            }
        }
        return absoluteOrRelative.replace(File.separatorChar, '/');
    }
}

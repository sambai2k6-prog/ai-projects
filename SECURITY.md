# SECURITY.md — JMIX Roles & Spring Security

> **Load this file when:** implementing security roles, OAuth2, or access control.
> Package: `com.talentflow.app.security`

---

## JMIX RESOURCE ROLES

```java
@ResourceRole(name = "HR Admin", code = "hr-admin", scope = SecurityScope.UI)
public interface HrAdminRole {
    @EntityPolicy(entityClass = JobDescription.class,
                  actions = {EntityPolicyAction.ALL})
    @EntityPolicy(entityClass = Candidate.class,
                  actions = {EntityPolicyAction.ALL})
    @EntityPolicy(entityClass = FeedbackReport.class,
                  actions = {EntityPolicyAction.ALL})
    @EntityPolicy(entityClass = PipelineRun.class,
                  actions = {EntityPolicyAction.ALL})
    @EntityAttributePolicy(entityClass = JobDescription.class,
                            attributes = "*", action = EntityAttributePolicyAction.MODIFY)
    @MenuPolicy(menuIds = {"JobDescriptionListView","PipelineDashboardView",
                            "CandidateListView","FeedbackReportView","AdminView"})
    @ViewPolicy(viewIds  = {"JobDescriptionListView","PipelineDashboardView",
                             "CandidateListView","FeedbackReportView"})
    void entityPermissions();
}

@ResourceRole(name = "Recruiter", code = "recruiter", scope = SecurityScope.UI)
public interface RecruiterRole {
    @EntityPolicy(entityClass = JobDescription.class,
                  actions = {EntityPolicyAction.READ})
    @EntityPolicy(entityClass = Candidate.class,
                  actions = {EntityPolicyAction.READ, EntityPolicyAction.UPDATE})
    @EntityPolicy(entityClass = FeedbackReport.class,
                  actions = {EntityPolicyAction.READ})
    @EntityPolicy(entityClass = InterviewSchedule.class,
                  actions = {EntityPolicyAction.READ, EntityPolicyAction.UPDATE})
    @MenuPolicy(menuIds = {"CandidateListView","PipelineDashboardView",
                            "FeedbackReportView","InterviewMonitorView"})
    void entityPermissions();
}

@ResourceRole(name = "Agent Service", code = "agent-service", scope = SecurityScope.API)
public interface AgentServiceRole {
    // API-only role — used by REST calls between modules
    @EntityPolicy(entityClass = Candidate.class,
                  actions = {EntityPolicyAction.ALL})
    @EntityPolicy(entityClass = FeedbackReport.class,
                  actions = {EntityPolicyAction.CREATE, EntityPolicyAction.UPDATE})
    @EntityPolicy(entityClass = InterviewSession.class,
                  actions = {EntityPolicyAction.ALL})
    void entityPermissions();
}
```

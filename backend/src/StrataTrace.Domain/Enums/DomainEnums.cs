namespace StrataTrace.Domain.Enums;

public enum UserRole { Inspector, Engineer, Administrator }
public enum StructureType { RoadBridge, PedestrianStructure, Building, Wall, Tank, Other }
public enum DefectCategory { Cracking, Spalling, Corrosion, Moisture, Displacement, Other }
public enum CaseStatus { Open, Monitoring, ReviewRequired, Escalated, Closed }
public enum Severity { Low, Moderate, High, Critical }
public enum DefectType { Crack, Spalling, CorrosionStaining, MoistureDeterioration, Displacement, Other }
public enum Orientation { Unknown, Vertical, Horizontal, Diagonal, NorthEastSouthWest, NorthWestSouthEast }
public enum MeasurementMethod { VisualGauge, CrackComparator, DigitalCaliper, Other }
public enum ReviewDecision { Accept, Monitor, Escalate, RequestEvidence, Close, Return }
public enum SyncStatus { Pending, InProgress, Synced, Failed, Conflict }
public enum OperationType { Create, Update, Delete }
public enum AuditAction { Created, Updated, Reviewed, Escalated, Closed, ConflictResolved, Login }

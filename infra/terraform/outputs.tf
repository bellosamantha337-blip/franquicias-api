locals {
  srv_host = replace(mongodbatlas_advanced_cluster.this.connection_strings[0].standard_srv, "mongodb+srv://", "")
}

output "cluster_srv" {
  description = "Connection string SRV del cluster (sin credenciales)"
  value       = mongodbatlas_advanced_cluster.this.connection_strings[0].standard_srv
}

output "mongodb_uri" {
  description = "URI lista para la variable MONGODB_URI"
  value       = "mongodb+srv://${var.db_username}:${urlencode(var.db_password)}@${local.srv_host}/${var.database_name}?retryWrites=true&w=majority"
  sensitive   = true
}

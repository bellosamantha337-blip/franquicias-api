variable "atlas_public_key" {
  description = "Public key de la API key de MongoDB Atlas (nivel organizacion)"
  type        = string
  sensitive   = true
}

variable "atlas_private_key" {
  description = "Private key de la API key de MongoDB Atlas"
  type        = string
  sensitive   = true
}

variable "atlas_org_id" {
  description = "ID de la organizacion en MongoDB Atlas"
  type        = string
}

variable "project_name" {
  description = "Nombre del proyecto que se crea en Atlas"
  type        = string
  default     = "franquicias"
}

variable "cluster_name" {
  description = "Nombre del cluster"
  type        = string
  default     = "franquicias-cluster"
}

variable "region" {
  description = "Region de AWS en formato Atlas (ej. US_EAST_1)"
  type        = string
  default     = "US_EAST_1"
}

variable "database_name" {
  description = "Base de datos que usa la aplicacion"
  type        = string
  default     = "franquicias"
}

variable "db_username" {
  description = "Usuario de base de datos para la aplicacion"
  type        = string
  default     = "franquicias-app"
}

variable "db_password" {
  description = "Password del usuario de base de datos"
  type        = string
  sensitive   = true
}

variable "allowed_cidr" {
  description = "Rango IP con acceso al cluster. 0.0.0.0/0 solo para pruebas."
  type        = string
  default     = "0.0.0.0/0"
}

pub mod args;
pub mod folder;
pub mod online;
pub mod payload;

#[derive(Debug, PartialEq)]
pub enum Failure {
	Cancelled,
	Message(String),
}

impl From<String> for Failure {
	fn from(message: String) -> Self {
		Failure::Message(message)
	}
}
